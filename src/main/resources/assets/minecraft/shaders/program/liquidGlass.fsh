#version 120

/*
 * Liquid glass composite pass — port of the Async/LiquidGlass model.
 *
 * Runs after the two blurArea passes: DiffuseSampler already holds the blurred screen.
 *
 * Compared to the first version this one builds a real bevel: the distance to the rounded
 * edge is turned into a height field (a quarter circle of radius `Thickness`), the surface
 * normal is the gradient of that field, and the refraction offset is derived from the normal
 * (surface + through-the-slab) instead of a single tan() term. Lighting follows the reference:
 * inner stroke, rim, inner glow, environment reflection and a few specular lights, biased
 * towards the top edge.
 *
 * Geometry is expressed in framebuffer pixels; `oneTexel` comes from the vanilla blit shader.
 */

uniform sampler2D DiffuseSampler;

varying vec2 texCoord;
varying vec2 oneTexel;

uniform vec4  Rect;          // x, y, width, height (pixels, origin bottom-left)
uniform float Radius;        // corner radius (pixels)
uniform float Thickness;     // bevel height / slab thickness (pixels)
uniform float Refract;       // refraction index
uniform float Refraction;    // refraction strength multiplier
uniform float Dispersion;    // chromatic dispersion
uniform float EdgeHighlight;
uniform float Specular;
uniform float Fresnel;
uniform float Alpha;
uniform vec4  Tint;          // rgba tint
uniform vec4  BgColor;       // panel colour painted inside the glass (rgba)

float rrSdf(vec2 point, vec2 halfSize, float radius) {
    vec2 q = abs(point) - halfSize + vec2(radius);
    return min(max(q.x, q.y), 0.0) + length(max(q, vec2(0.0))) - radius;
}

float bevelHeight(float distanceInside, float zRadius) {
    if (distanceInside <= 0.0) {
        return 0.0;
    }
    if (distanceInside >= zRadius) {
        return zRadius;
    }
    return sqrt(distanceInside * (2.0 * zRadius - distanceInside));
}

vec3 sampleRgb(vec2 uv, vec2 chromaOffset) {
    vec2 clamped = clamp(uv, vec2(0.0), vec2(1.0));
    return vec3(
        texture2D(DiffuseSampler, clamp(uv + chromaOffset, vec2(0.0), vec2(1.0))).r,
        texture2D(DiffuseSampler, clamped).g,
        texture2D(DiffuseSampler, clamp(uv - chromaOffset, vec2(0.0), vec2(1.0))).b
    );
}

vec3 applyGlassLighting(vec3 color, float sdf, float edge, float depth,
                        vec3 normal, float topBias) {
    color *= 1.0 + 0.06 * depth * clamp(Specular + Fresnel, 0.0, 1.0);

    float fres = pow(1.0 - abs(normal.z), 4.0) * Fresnel;

    // Thin bright line right at the border. It has to span a few pixels: a one pixel band along a
    // 45 degree corner has no antialiasing of its own and reads as a dotted, jagged line.
    float innerStroke = smoothstep(-4.0, -3.0, sdf) * (1.0 - smoothstep(-1.5, 0.0, sdf));
    innerStroke *= (0.4 + 0.6 * topBias);

    float rim = edge * EdgeHighlight * 0.22 * (0.5 + 0.5 * topBias);
    float innerGlow = smoothstep(5.0, 0.0, -sdf) * EdgeHighlight * 0.15 * (0.5 + 0.5 * topBias);
    float envRefl = (normal.y * 0.5 + 0.5) * fres * 0.08;

    float totalSpec = 0.0;
    if (Specular > 0.001) {
        vec3 viewDir = vec3(0.0, 0.0, 1.0);
        vec3 light1 = normalize(vec3(0.4, 0.7, 1.0));
        float spec1 = pow(max(dot(normal, normalize(light1 + viewDir)), 0.0), 90.0);
        vec3 light2 = normalize(vec3(-0.3, -0.5, 1.0));
        float spec2 = pow(max(dot(normal, normalize(light2 + viewDir)), 0.0), 50.0) * 0.3;
        vec3 light3 = normalize(vec3(0.1, 0.3, 1.0));
        float specBroad = pow(max(dot(normal, light3), 0.0), 6.0) * 0.1;
        vec3 light4 = normalize(vec3(0.0, 0.9, 0.4));
        float spec4 = pow(max(dot(normal, normalize(light4 + viewDir)), 0.0), 120.0) * 0.6;
        totalSpec = (spec1 + spec2 + specBroad + spec4) * Specular;
    }

    color += vec3(totalSpec);
    color += vec3(rim + innerGlow);
    color += vec3(innerStroke * EdgeHighlight * 0.55);
    color += vec3(envRefl);
    return mix(color, vec3(1.0), fres * 0.2);
}

void main() {
    vec2 screen = 1.0 / oneTexel;
    vec2 frag = texCoord * screen;

    vec2 halfSize = max(Rect.zw * 0.5, vec2(0.5));
    vec2 localPx = frag - (Rect.xy + halfSize);

    float radius = clamp(Radius, 0.0, min(halfSize.x, halfSize.y));
    float sdf = rrSdf(localPx, halfSize, radius);

    // One and a half pixel wide coverage, used as the composite alpha so the rounded corners
    // fade out smoothly instead of being cut by a hard stencil mask.
    float mask = 1.0 - smoothstep(-1.5, 0.5, sdf);
    if (mask <= 0.001) {
        gl_FragColor = vec4(0.0);
        return;
    }

    // Plain blur: nothing to refract, tint or light, so skip the whole glass model. This is the
    // path used by every "Normal" style caller and costs a single texture fetch.
    if (Refraction <= 0.001 && Dispersion <= 0.001 && BgColor.a <= 0.001 &&
        EdgeHighlight <= 0.001 && Specular <= 0.001 && Fresnel <= 0.001) {
        gl_FragColor = vec4(texture2D(DiffuseSampler, texCoord).rgb, mask * clamp(Alpha, 0.0, 1.0));
        return;
    }

    float inside = -sdf;
    float edge = smoothstep(8.0, 0.0, inside);
    float zRadius = max(Thickness, 1.0);

    // The nearest edge switches on the diagonal inside a tight corner. Keep the
    // actual SDF for coverage and slope, but turn the normal around the inner
    // edge of the bevel, where the slope has already faded to zero.
    const float e = 2.0;
    // Reserve e for slope samples and e for the direction fade, so straight
    // edges reach zero slope before the direction starts fading.
    float reach = max(radius, zRadius + 2.0 * e);
    vec2 inner = max(halfSize - vec2(reach), vec2(0.0));
    vec2 outward = localPx - clamp(localPx, -inner, inner);
    // Also fade through the centre of panels too thin to fit two full bevels.
    vec2 direction = outward / max(length(outward), e);

    float hC = bevelHeight(inside, zRadius);
    float slope = (bevelHeight(inside + e, zRadius) - bevelHeight(inside - e, zRadius)) / (2.0 * e);
    vec2 hGrad = -direction * slope;
    vec3 normal = normalize(vec3(-hGrad, 1.0));
    float depth = smoothstep(0.0, zRadius, inside);

    // Refraction: surface bend plus the light travelling through the slab, pulled towards the
    // centre as the ray gets deeper.
    float ior = max(Refract, 1.0);
    float refrPow = 1.0 - 1.0 / ior;
    float slab = hC * 2.0;
    float slabNorm = slab / max(zRadius * 2.0, 1.0);
    vec2 surfaceRefr = hGrad * refrPow;
    vec2 throughRefr = surfaceRefr * slabNorm * 0.5;
    float strength = Refraction * 0.7;
    vec2 refrPx = (surfaceRefr * 2.0 + throughRefr) * strength * 30.0;
    vec2 centerDir = -localPx / max(halfSize, vec2(1.0));
    refrPx += centerDir * strength * 4.0 * depth;

    vec2 pxToUv = vec2(1.0, 1.0) / screen;
    vec2 refraction = refrPx * pxToUv;

    float chromaScale = Dispersion * 0.2 * edge;
    vec2 chromaOffset = normal.xy * chromaScale * pxToUv;

    vec3 color = sampleRgb(texCoord + refraction, chromaOffset);

    // Tint + a very slight cool cast, like the reference material.
    color = mix(color, color * vec3(0.92, 0.95, 1.05), Tint.a * 0.8);
    color = mix(color, Tint.rgb, Tint.a * 0.35);

    // The panel body is painted here instead of on top of the glass, so it shares the exact same
    // antialiased SDF edge (a separate polygon could never line up pixel for pixel).
    color = mix(color, BgColor.rgb, BgColor.a);

    float topBias = 0.5 + 0.5 * (localPx.y / max(halfSize.y, 1.0));
    color = applyGlassLighting(color, sdf, edge, depth, normal, topBias);

    gl_FragColor = vec4(color, mask * clamp(Alpha, 0.0, 1.0));
}
