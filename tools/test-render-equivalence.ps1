param(
    [string]$BaselineRef = 'HEAD',
    [string]$JavaHome = $env:JAVA_HOME
)
$ErrorActionPreference = 'Stop'
$repo = Split-Path -Parent $PSScriptRoot
$sourcePath = 'src/main/java/net/ccbluex/liquidbounce/utils/render/RenderUtils.java'
$before = (git -C $repo show "${BaselineRef}:$sourcePath") -join "`n"
if ($LASTEXITCODE -ne 0) { throw 'Cannot read baseline RenderUtils.' }
$after = Get-Content -LiteralPath (Join-Path $repo $sourcePath) -Raw

# Extract the real production methods, including their GL state calls, into a recording harness.
function Get-Block([string]$source, [string]$marker) {
    $start = $source.IndexOf($marker)
    if ($start -lt 0) { throw "Missing source block: $marker" }
    $open = $source.IndexOf('{', $start)
    $depth = 1
    $end = $open + 1
    while ($depth -gt 0 -and $end -lt $source.Length) {
        if ($source[$end] -eq '{') { $depth++ }
        if ($source[$end] -eq '}') { $depth-- }
        $end++
    }
    return $source.Substring($start, $end - $start)
}
function Get-Renderer([string]$source, [string]$name) {
    $blocks = @(
        (Get-Block $source 'public enum Corner'),
        (Get-Block $source 'public enum RoundedCorners'),
        (Get-Block $source 'private static void drawRoundedRectangle'),
        (Get-Block $source 'private static void renderRoundedBorder')
    )
    if ($source.Contains('private static float[] orderPoints')) {
        $blocks += Get-Block $source 'private static float[] orderPoints'
    }
    $cacheStart = $source.IndexOf('private static final Corner[] ROUNDED_CORNER_ORDER')
    if ($cacheStart -ge 0) {
        $cacheEnd = $source.IndexOf('public enum RoundedCorners', $cacheStart)
        $blocks += $source.Substring($cacheStart, $cacheEnd - $cacheStart)
    }
    return "static class $name {`n" + (($blocks -join "`n").Replace(
        'net.minecraft.client.renderer.WorldRenderer', 'WorldRenderer')) + "`n}"
}
$harness = @'
import java.util.*;
public class RenderEquivalence {
    static final int GL_BLEND=1, GL_TEXTURE_2D=2, GL_SRC_ALPHA=3, GL_ONE_MINUS_SRC_ALPHA=4,
        GL_LINE_SMOOTH=5, GL_TRIANGLE_FAN=6, GL_LINE_LOOP=7, GL_LINE_STRIP=8;
    static List<String> trace = new ArrayList<>();
    static void glPushMatrix() { trace.add("push"); }
    static void glPopMatrix() { trace.add("pop"); }
    static void glEnable(int x) { trace.add("enable"+x); }
    static void glDisable(int x) { trace.add("disable"+x); }
    static void glBlendFunc(int x,int y) { trace.add("blend"+x+","+y); }
    static void glLineWidth(float x) { trace.add("width"+Float.floatToIntBits(x)); }
    static void glColor4f(float r,float g,float b,float a) {
        trace.add("color"+Float.floatToIntBits(r)+","+Float.floatToIntBits(g)+","+
            Float.floatToIntBits(b)+","+Float.floatToIntBits(a));
    }
    static class GlStateManager { static void resetColor() { trace.add("reset"); } }
    static class DefaultVertexFormats { static final int POSITION=1; }
    static class WorldRenderer {
        void begin(int mode,int format) { trace.add("begin"+mode+","+format); }
        WorldRenderer pos(double x,double y,double z) {
            trace.add("pos"+Double.doubleToLongBits(x)+","+Double.doubleToLongBits(y)+","+
                Double.doubleToLongBits(z));
            return this;
        }
        void endVertex() { trace.add("vertex"); }
    }
    static class Tessellator {
        static final Tessellator INSTANCE = new Tessellator();
        final WorldRenderer buffer = new WorldRenderer();
        static Tessellator getInstance() { return INSTANCE; }
        WorldRenderer getWorldRenderer() { return buffer; }
        void draw() { trace.add("draw"); }
    }
    static void check(List<String> expected, String label) {
        if (!expected.equals(trace)) throw new AssertionError(label+"\n"+expected+"\n"+trace);
    }
    public static void main(String[] args) {
        Random random = new Random(82741);
        int cases = 0;
        for (int i=0; i<1000; i++) {
            float x1=random.nextFloat()*2000-1000, y1=random.nextFloat()*2000-1000;
            float x2=i%13==0 ? x1 : random.nextFloat()*2000-1000;
            float y2=i%17==0 ? y1 : random.nextFloat()*2000-1000;
            float radius=i%7==0 ? 0 : random.nextFloat()*200-10;
            int color=random.nextInt();
            float width=random.nextFloat()*5;
            for (Before.RoundedCorners corners : Before.RoundedCorners.values()) {
                trace = new ArrayList<>();
                Before.drawRoundedRectangle(x1,y1,x2,y2,.1f,.4f,.8f,.6f,radius,corners);
                List<String> expected = trace;
                trace = new ArrayList<>();
                After.drawRoundedRectangle(x1,y1,x2,y2,.1f,.4f,.8f,.6f,radius,
                    After.RoundedCorners.valueOf(corners.name()));
                check(expected, "fill "+i+" "+corners);
                cases++;
            }
            for (boolean bottom : new boolean[]{false,true}) {
                trace = new ArrayList<>();
                Before.renderRoundedBorder(x1,y1,x2,y2,color,width,radius,bottom);
                List<String> expected = trace;
                trace = new ArrayList<>();
                After.renderRoundedBorder(x1,y1,x2,y2,color,width,radius,bottom);
                check(expected, "border "+i+" "+bottom);
                cases++;
            }
        }
        System.out.println("PASS: "+cases+" cases; vertex bits, draw modes and GL state calls identical.");
    }
'@
$harness += "`n" + (Get-Renderer $before 'Before') + "`n" + (Get-Renderer $after 'After') + "`n}"
$output = Join-Path $repo 'build/render-equivalence'
New-Item -ItemType Directory -Path $output -Force | Out-Null
$javaFile = Join-Path $output 'RenderEquivalence.java'
[IO.File]::WriteAllText($javaFile, $harness)
& (Join-Path $JavaHome 'bin/javac.exe') -encoding UTF-8 -d $output $javaFile
if ($LASTEXITCODE -ne 0) { throw 'Harness compilation failed.' }
& (Join-Path $JavaHome 'bin/java.exe') -cp $output RenderEquivalence
if ($LASTEXITCODE -ne 0) { throw 'Rendering equivalence check failed.' }
