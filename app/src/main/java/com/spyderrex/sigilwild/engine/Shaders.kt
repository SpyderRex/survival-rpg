package com.spyderrex.sigilwild.engine

/** GLSL ES 3.00 shaders. Kept simple and cheap for entry-level phones. */
object Shaders {
    const val ES_HEADER = "#version 300 es\nprecision highp float;\nprecision highp int;\nprecision mediump sampler2D;\nprecision mediump sampler2DArray;\n"

    /** The light everything is seen by. Worked out at the corners of things, not at every dot: a small phone has far fewer corners than dots. */
    private const val LIGHT = """
uniform float uDaylight;
uniform vec3 uSunLight;      // color of full sky light right now
uniform vec3 uFogCol;
uniform vec2 uFog;           // start, end
uniform vec3 uCam;
uniform vec4 uDyn[4];        // xyz, radius
uniform vec4 uDynCol[4];
uniform int uDynCount;
uniform float uBright;
uniform vec4 uSea;          // the sea's surface here, is it one of the lower stretches, how bright its ripples are, how it glows of its own accord
uniform vec3 uSeaK;         // how quickly the light goes, going down: red first, then green, then blue
uniform vec3 uKey;          // toward the sun, or at night the moon
uniform vec3 uSunAt;        // toward the sun itself
uniform vec3 uHaze;         // what the air looks like, looking toward it
uniform vec3 uAir;          // how sunny it is, how much the clouds' shadows show, and the time

vec3 dynLight(vec3 wp){
  vec3 acc = vec3(0.0);
  for (int i = 0; i < 4; i++) {
    if (i >= uDynCount) break;
    vec3 d = uDyn[i].xyz - wp;
    float a = clamp(1.0 - length(d) / uDyn[i].w, 0.0, 1.0);
    acc += uDynCol[i].rgb * a * a;
  }
  return acc;
}
// a lamp in broad daylight, or two lamps together, shouldn't bleach the ground
vec3 knee(vec3 L){ float m = max(L.r, max(L.g, L.b)) - 1.2; return m > 0.0 ? L * ((1.2 + m / (1.0 + 2.5 * m)) / (m + 1.2)) : L; }
vec4 fogAt(vec3 wp){
  vec3 v = wp - uCam; float d = max(length(v), 0.001);
#ifdef LITE
  return vec4(uFogCol, smoothstep(uFog.x, uFog.y, d));
#endif
  float s = max(dot(v / d, uSunAt), 0.0); s *= s; s *= s;       // to the fourth
  float s2 = s * s; float s4 = s2 * s2;
  return vec4(uFogCol + uHaze * (s * 0.16 + s4 * s4 * 0.30), smoothstep(uFog.x, uFog.y, d));
}
// the shadows of clouds, going over the land
float clouded(vec3 p){
#ifdef LITE
  return 1.0;
#endif
  if (uAir.y <= 0.0) return 1.0;
  vec2 q = p.xz * 0.023 + vec2(uAir.z * 0.036, uAir.z * 0.013);
  float n = sin(q.x + 1.7 * sin(q.y * 0.8 + 1.3)) * sin(q.y * 1.3 + 1.4 * sin(q.x * 0.7));
  return 1.0 - uAir.y * smoothstep(0.05, 0.6, n);
}
"""

    val CHUNK_VS = LIGHT + """
layout(location = 0) in uvec4 aPos;
layout(location = 1) in uvec4 aInfo;
uniform mat4 uViewProj;
uniform vec3 uChunk;
uniform float uTime;
uniform vec3 uLeafTint;
uniform vec3 uGrassTint;
uniform float uSnow;
uniform float uWarp;
uniform vec3 uRockTint;
uniform vec3 uSoilTint;
uniform vec3 uWaterTint;
uniform vec3 uLeafTint2;
uniform float uWet;         // how rain-soaked the open ground is
uniform vec3 uEye;
uniform vec3 uSeaTint;
out vec3 vUV;               // where on the tile, and which tile
out vec3 vA;                // what the tile's color is multiplied by
out vec3 vB;                // and what's laid over it
out vec4 vFog;
out vec3 vWP;
out vec3 vK;                // how it fades when it's in the way, how much the water ripples over it, and is it water
void main(){
  vec3 p = (vec3(aPos.xyz) - 64.0) / 16.0 + uChunk;
  // soft style: a slow, gentle warp of space so no line in the world is perfectly straight
#ifndef LITE
  if (uWarp > 0.0) {
    vec3 q = p * 0.37;
    p += vec3(sin(q.z * 1.7 + q.y * 0.9) + 0.5 * sin(q.x * 2.3 + q.z * 0.7), 0.6 * sin(q.x * 1.3 + q.z * 1.9), sin(q.x * 1.9 + q.y * 1.1) + 0.5 * sin(q.z * 2.1 + q.x * 0.8)) * vec3(0.09, 0.05, 0.09) * uWarp;
  }
#endif
  uint tile = aPos.w & 255u;
  uint du = (aPos.w >> 8u) & 15u; uint dv = aPos.w >> 12u;     // how much of the tile this face shows, in sixteenths (0: all of it)
  uint corner = aInfo.x & 3u;
  uint nrm = (aInfo.x >> 2u) & 7u;
  float fade = float(aInfo.x >> 5u);      // 0 land, 1 fades when in the way, 2 only when right in the way (trunks)
  vec2 cuv = corner == 0u ? vec2(0.0, 1.0) : corner == 1u ? vec2(1.0, 1.0) : corner == 2u ? vec2(1.0, 0.0) : vec2(0.0, 0.0);
  if (du > 0u) cuv.x *= float(du) / 16.0;
  if (dv > 0u) cuv.y *= float(dv) / 16.0;
  bool leafy = tile == 8u || tile == 128u || tile == 56u || tile == 95u || tile == 125u || tile == 127u || tile == 90u;
  // plants sway at the top, and leaves stir
  if (nrm == 6u && corner >= 2u) { p.x += sin(uTime * 1.7 + p.x * 0.9 + p.z * 0.7) * 0.06; p.z += cos(uTime * 1.3 + p.x * 0.6) * 0.05; }
#ifndef LITE
  else if (leafy) { p.x += sin(uTime * 1.1 + p.x * 0.7 + p.z * 0.9 + p.y * 0.5) * 0.035; p.z += cos(uTime * 0.9 + p.x * 0.8 + p.y * 0.6) * 0.03; }
#endif
  // water surface breathes
  bool water = tile == 5u;
  if (water && nrm == 2u) p.y += sin(uTime * 1.2 + p.x * 0.8 + p.z * 0.6) * 0.04 - 0.04;
  vUV = vec3(cuv, float(tile)); vWP = p;
  float skyIn = float(aInfo.z & 15u) / 15.0;
  float deep = float(aInfo.z >> 4u) * 2.0;
  float blk = float(aInfo.w) / 15.0;
  // which way it faces: the sun picks out one side of everything and leaves the other cool
  vec3 N = nrm == 0u ? vec3(1.0, 0.0, 0.0) : nrm == 1u ? vec3(-1.0, 0.0, 0.0) : nrm == 2u ? vec3(0.0, 1.0, 0.0) : nrm == 3u ? vec3(0.0, -1.0, 0.0) : nrm == 4u ? vec3(0.0, 0.0, 1.0) : nrm == 5u ? vec3(0.0, 0.0, -1.0) : vec3(0.0, 0.6, 0.0);
  float nd = max(dot(N, uKey), 0.0);
  float open = skyIn * uAir.x;
  float sh = nrm == 2u ? 1.0 : nrm == 3u ? 0.55 : nrm < 2u ? 0.8 : nrm == 6u ? 0.92 : 0.68;
  float lit = nrm == 2u ? 0.9 + 0.13 * uKey.y : nrm == 3u ? 0.55 : nrm == 6u ? 0.94 : 0.64 + 0.42 * nd;
  sh = mix(sh, lit, open);
  vec3 tone = mix(vec3(1.0), mix(vec3(0.90, 0.96, 1.12), vec3(1.07, 1.01, 0.91), min(nd * 1.35, 1.0)), open * 0.85);
  float ao = 0.42 + 0.58 * float(aInfo.y) / 3.0;
  vec3 sun = uSunLight * skyIn * skyIn * tone * mix(1.0, clouded(p), step(0.8, skyIn));
  // under water the sun goes out a little at a time, and near the top it ripples
  float dp = uSea.y > 0.5 ? max(uSea.x - p.y, 0.0) : deep;
  float ripple = 0.0;
  if (dp > 0.0) { sun *= exp(-uSeaK * dp); if (dp < 22.0) ripple = uSea.z * (1.0 - dp / 22.0) * skyIn; sun += uSea.w * vec3(0.9, 0.35, 0.12); }
  vec3 torch = mix(vec3(1.0, 0.76, 0.48), vec3(0.5, 1.08, 1.0), clamp(dp / 34.0, 0.0, 0.85)) * pow(blk, 1.35) * (1.15 + min(dp, 60.0) * 0.012);
  vec3 L = knee(max(sun, torch) + vec3(0.07, 0.072, 0.09) + dynLight(p)) * sh * ao * uBright;
  // rain darkens what lies open to the sky, and makes it shine a little where you look along it
  float shine = 0.0;
  if (uWet > 0.0 && !water && deep < 0.5) { vec3 e = normalize(uEye - p); float wet = uWet * smoothstep(0.86, 1.0, skyIn) * (nrm == 2u ? 1.0 + 1.6 * pow(1.0 - clamp(e.y, 0.0, 1.0), 3.0) : 0.7); L *= 1.0 - 0.26 * min(wet, 1.0); shine = max(wet - 1.0, 0.0) * 0.16; }
  // seasons: leaves turn and grass browns; winter lays snow on open grass
  vec3 tint = vec3(1.0); float snow = 0.0;
  if (tile == 8u) tint = uLeafTint;
  else if (tile == 0u || tile == 43u || tile == 1u) { tint = uGrassTint; if (tile == 0u && nrm == 2u) snow = uSnow * skyIn; }
  // every other world washes its own colors over stone, soil, sea and leaf
  else if (tile == 3u || tile == 10u || tile == 13u || tile == 12u || tile == 70u || tile == 139u || tile == 87u || tile == 88u) tint = uRockTint;
  else if (tile == 2u || tile == 4u || tile == 61u || tile == 126u || tile == 134u || tile == 135u || tile == 86u || tile == 15u || tile == 17u) tint = uSoilTint;
  else if (water) tint = uWaterTint;
  else if (leafy) tint = uLeafTint2;
  if (tile >= 144u && tile <= 161u && tile != 155u && tile != 157u && tile != 159u) tint = uSeaTint;
  // no two stretches of ground are quite the same shade
#ifndef LITE
  if (nrm == 2u && fade < 0.5 && !water) tint *= 1.0 + 0.05 * sin(p.x * 0.31 + 1.7 * sin(p.z * 0.19)) * sin(p.z * 0.27 + sin(p.x * 0.13));
#endif
  vA = tint * (1.0 - snow) * L; vB = vec3(0.92, 0.94, 0.98) * snow * L + uFogCol * shine;
  // sun coming through the leaves
#ifndef LITE
  if (leafy || nrm == 6u) vA *= 1.0 + 0.22 * open * pow(max(dot(normalize(p - uCam), uSunAt), 0.0), 3.0);
#endif
  vFog = fogAt(p);
  vK = vec3(fade, ripple, water && nrm == 2u ? 1.0 : 0.0);
  gl_Position = uViewProj * vec4(p, 1.0);
}
"""

    private const val GROUND = """
uniform sampler2DArray uAtlas;
uniform highp float uTime;
in highp vec3 vUV;
in mediump vec3 vA;
in mediump vec3 vB;
in mediump vec4 vFog;
in highp vec3 vWP;
in mediump vec3 vK;
out mediump vec4 fragColor;
// light through moving water, on whatever's under it
mediump float rippled(){ highp vec2 q = vWP.xz * 0.9 + vec2(uTime * 0.35, -uTime * 0.27); mediump float r = abs(sin(q.x + sin(q.y * 1.3 + uTime * 0.6)) + sin(q.y * 1.1 + sin(q.x * 0.9 - uTime * 0.5))); r = max(1.0 - r, 0.0); return 1.0 + vK.y * r * r * r; }
"""
    /** Plain land: nothing see-through about it, so the phone can skip whatever is hidden behind it. */
    val SOLID_FS = GROUND + """
void main(){
  mediump vec3 c = texture(uAtlas, vUV).rgb * vA + vB;
  if (vK.y > 0.01) c *= rippled();
  fragColor = vec4(mix(c, vFog.rgb, vFog.a), 1.0);
}
"""
    /** Leaves, plants, walls and roofs: full of holes, and they get out of your way. */
    val CHUNK_FS = GROUND + """
uniform vec3 uCam;
uniform vec4 uSee;          // the player's chest, and how wide to clear the view around it
uniform float uCutY;        // cutaway height (underground, or under somebody's roof)
uniform highp vec4 uCutBox;       // and how much of the world it goes for
uniform vec4 uCutWay;       // which way you're looking (x, z); how much lower the walls are on your side of the room; how wide to clear what's outside in front of it
bool boxed(highp vec3 p){ return p.x > uCutBox.x && p.x < uCutBox.z && p.z > uCutBox.y && p.z < uCutBox.w; }
// has it been lifted away with the roof? The walls between you and the camera go down to the waist, a block at a time
bool lifted(highp vec3 p, highp vec3 cam){
  if (p.y > uCutY) return true;
  if (uCutWay.z <= 0.0 || p.y < uCutY - uCutWay.z) return false;
  highp vec2 a = p.xz - cam.xz; highp vec2 q = floor(p.xz + a * (0.02 / max(length(a), 0.01))) + 0.5;
  return p.y > uCutY - uCutWay.z * smoothstep(-0.95, 0.25, dot(uSee.xz - q, uCutWay.xy));
}
void main(){
  bool inn = boxed(vWP);
  if (inn && lifted(vWP, uCam)) discard;
  // trees, plants and roofs between the camera and you melt away, so you can always see yourself
  if (vK.x > 0.5 && uSee.w > 0.0 && vWP.y > uSee.y - 1.2) {
    vec3 a = uSee.xyz - uCam; float L = max(length(a), 0.01); vec3 dir = a / L;
    vec3 v = vWP - uCam; float along = dot(v, dir);
    float keep = 1.0;
    if (along < L - 0.6) { float R = (uCutWay.w > 0.0 && !inn ? uCutWay.w : vK.x > 1.5 ? 0.9 : uSee.w) * (0.6 + 0.4 * clamp(along / L, 0.0, 1.0)); keep = smoothstep(R * 0.75, R, length(v - dir * along)); }
    keep = min(keep, smoothstep(1.3, 2.4, length(v)));
    if (keep < 0.999 && keep <= fract(52.9829189 * fract(dot(gl_FragCoord.xy, vec2(0.06711056, 0.00583715))))) discard;
  }
  mediump vec4 t = texture(uAtlas, vUV);
  if (t.a < 0.5) discard;
  mediump vec3 c = t.rgb * vA + vB;
  if (vK.y > 0.01) c *= rippled();
  fragColor = vec4(mix(c, vFog.rgb, vFog.a), 1.0);
}
"""
    /** Water, ice and glass. Water looks back at the sky: more of it the lower you look, and the sun comes off it in pieces. */
    val WATER_FS = GROUND + """
uniform vec3 uCam;
uniform vec3 uSunAt;
uniform vec3 uZen;
uniform vec3 uHor;
uniform vec3 uGlint;
uniform vec4 uSee;
uniform float uCutY;        // cutaway height (underground, or under somebody's roof)
uniform highp vec4 uCutBox;       // and how much of the world it goes for
uniform vec4 uCutWay;       // which way you're looking (x, z); how much lower the walls are on your side of the room; how wide to clear what's outside in front of it
bool boxed(highp vec3 p){ return p.x > uCutBox.x && p.x < uCutBox.z && p.z > uCutBox.y && p.z < uCutBox.w; }
// has it been lifted away with the roof? The walls between you and the camera go down to the waist, a block at a time
bool lifted(highp vec3 p, highp vec3 cam){
  if (p.y > uCutY) return true;
  if (uCutWay.z <= 0.0 || p.y < uCutY - uCutWay.z) return false;
  highp vec2 a = p.xz - cam.xz; highp vec2 q = floor(p.xz + a * (0.02 / max(length(a), 0.01))) + 0.5;
  return p.y > uCutY - uCutWay.z * smoothstep(-0.95, 0.25, dot(uSee.xz - q, uCutWay.xy));
}
void main(){
  if (boxed(vWP) && lifted(vWP, uCam)) discard;
  mediump vec4 t = texture(uAtlas, vUV);
  mediump vec3 c = t.rgb * vA + vB; mediump float a = t.a;
  if (vK.z > 0.5) {
    highp vec3 e = uCam - vWP; highp float d = length(e); e /= d;
    if (e.y > 0.0) {
      highp vec2 q = vWP.xz; mediump float far = 1.0 / (1.0 + d * 0.05);
      mediump vec2 w = vec2(cos(q.x * 1.9 + uTime * 1.25) + cos(q.x * 0.7 - q.y * 1.3 + uTime * 0.9) + 0.6 * cos(q.x * 3.7 + q.y * 2.9 - uTime * 2.1), cos(q.y * 1.7 - uTime * 1.1) + cos(q.y * 0.8 + q.x * 1.1 + uTime * 0.7) + 0.6 * cos(q.y * 4.1 - q.x * 2.3 + uTime * 1.9));
      highp vec3 n = normalize(vec3(w.x * 0.075 * far, 1.0, w.y * 0.075 * far));
      mediump float f = 1.0 - max(dot(n, e), 0.0); f *= f; f = 0.03 + 0.97 * f * f;
      highp vec3 r = reflect(-e, n); mediump float up = smoothstep(-0.02, 0.55, r.y);
      mediump vec3 sky = mix(uHor, uZen, up);
      c = mix(c, sky, f * 0.78);
      highp float s = max(dot(r, uSunAt), 0.0); s *= s; s *= s; s *= s; s *= s; s *= s; s *= s;
      c += uGlint * (s * 1.5 + smoothstep(0.93, 1.0, r.y) * 0.02);
      a = clamp(a + f * 0.6 + s, 0.0, 0.97);
    }
  }
  fragColor = vec4(mix(c, vFog.rgb, vFog.a), a);
}
"""

    /** Boxes for creatures and the player. */
    val BOX_VS = LIGHT + """
layout(location = 0) in vec3 aPos;
layout(location = 1) in vec3 aNrm;
layout(location = 2) in vec4 iPos;    // center, yaw
layout(location = 3) in vec4 iHalf;   // half size, swing
layout(location = 4) in vec4 iCol;    // rgb, light
layout(location = 5) in vec4 iExt;    // emissive, roll, scale, unused
uniform mat4 uViewProj;
uniform vec3 uSunDir;
uniform float uCutY;
uniform vec4 uCutBox;
out vec3 vC;
out vec4 vFog;
void main(){
  vec3 v = aPos * iHalf.xyz * iExt.z;
  vec3 n = aNrm;
  float cs = cos(iHalf.w), ss = sin(iHalf.w);
  v = vec3(v.x * cs - v.y * ss, v.x * ss + v.y * cs, v.z);
  n = vec3(n.x * cs - n.y * ss, n.x * ss + n.y * cs, n.z);
  float cr = cos(iExt.y), sr = sin(iExt.y);
  v = vec3(v.x, v.y * cr - v.z * sr, v.y * sr + v.z * cr);
  n = vec3(n.x, n.y * cr - n.z * sr, n.y * sr + n.z * cr);
  float c = cos(iPos.w), s = sin(iPos.w);
  vec3 w = iPos.xyz + vec3(v.x * c - v.z * s, v.y, v.x * s + v.z * c);
  n = vec3(n.x * c - n.z * s, n.y, n.x * s + n.z * c);
  // every box is a little rounded: lit from the sun's side, cool from the other, with a thread of light round the edge
  float nd = max(dot(n, uSunDir), 0.0);
  vec3 tone = mix(vec3(1.0), mix(vec3(0.90, 0.95, 1.12), vec3(1.08, 1.02, 0.92), min(nd * 1.3, 1.0)), 0.75);
  float side = (0.60 + 0.42 * nd) * (0.86 + 0.20 * n.y);
  float top = max(max(uSunLight.r, uSunLight.g), max(uSunLight.b, 0.05));
  vec3 L = knee(vec3(iCol.a) * mix(vec3(1.0), uSunLight / top, 0.5) * tone + vec3(0.04) + dynLight(w));
  vec3 e = normalize(uCam - w); float rim = 1.0 - max(dot(n, e), 0.0); rim = rim * rim * rim;
  vec3 k = iCol.rgb * L * side * uBright + (iCol.rgb * 0.5 + 0.12) * L * rim * 0.26;
  vC = mix(k, iCol.rgb * 1.4, iExt.x);
  vFog = fogAt(w);
  gl_Position = iPos.y > uCutY + 0.5 && iPos.x > uCutBox.x && iPos.x < uCutBox.z && iPos.z > uCutBox.y && iPos.z < uCutBox.w ? vec4(2.0, 2.0, 2.0, 1.0) : uViewProj * vec4(w, 1.0);
}
"""

    val BOX_FS = """
in mediump vec3 vC;
in mediump vec4 vFog;
out mediump vec4 fragColor;
void main(){ fragColor = vec4(mix(vC, vFog.rgb, vFog.a), 1.0); }
"""

    /** Danger, marked on the ground: it fills, and when it's full, that's when it lands. */
    val MARK_VS = """
layout(location = 0) in vec2 aCorner;
layout(location = 1) in vec4 iPos;    // xyz, turn
layout(location = 2) in vec4 iExt;    // half length, half width, which shape, how full
layout(location = 3) in vec4 iCol;
uniform mat4 uViewProj;
out vec2 vUV;
out vec4 vCol;
out vec3 vS;
void main(){
  float c = cos(iPos.w); float s = sin(iPos.w); vec2 q = aCorner * iExt.xy;
  vUV = aCorner; vCol = iCol; vS = vec3(iExt.z, iExt.w, iExt.x / max(iExt.y, 0.01));
  gl_Position = uViewProj * vec4(iPos.xyz + vec3(q.x * c - q.y * s, 0.0, q.x * s + q.y * c), 1.0);
}
"""
    val MARK_FS = """
uniform float uTime;
uniform float uFaint;
in vec2 vUV;
in vec4 vCol;
in vec3 vS;
out vec4 fragColor;
void main(){
  float a; float hot = 0.0; float d = length(vUV); float k = min(vS.y, 1.0);
  if (vS.x < 0.5) {            // a burst
    if (d > 1.0) discard;
    float edge = smoothstep(0.84, 0.93, d) * (1.0 - smoothstep(0.96, 1.0, d));
    float fill = 1.0 - smoothstep(k - 0.05, k, d);
    a = 0.20 + 0.36 * fill + 0.8 * edge; hot = smoothstep(0.82, 1.0, k);
  } else if (vS.x < 1.5) {     // a ring, rolling out
    if (d > 1.0) discard;
    float at = max(vS.y - 1.0, 0.0);
    if (vS.y < 1.0) { a = 0.10 + 0.5 * smoothstep(0.05, 0.0, abs(d - 0.16 * k)) + 0.35 * smoothstep(0.03, 0.0, abs(d - 0.98)) + 0.12 * k; }
    else { float w = d - at; a = smoothstep(0.075, 0.0, abs(w)) * 0.95 + (w < 0.0 ? 0.25 * smoothstep(-0.3, 0.0, w) : 0.0); hot = 0.4; }
  } else if (vS.x < 2.5) {     // a line
    float u = vUV.x * 0.5 + 0.5; float ex = 1.0 - abs(vUV.y); float ey = min(u, 1.0 - u) * 2.0 * vS.z;
    float edge = 1.0 - smoothstep(0.06, 0.16, min(ex, ey));
    a = 0.22 + 0.38 * (1.0 - smoothstep(k - 0.04, k, u)) + 0.75 * edge; hot = smoothstep(0.82, 1.0, k);
  } else {                     // a pool
    float g = atan(vUV.y, vUV.x); float r = 0.86 + 0.07 * sin(g * 5.0 + uTime * 1.3) + 0.05 * sin(g * 9.0 - uTime * 1.9);
    if (d > r) discard;
    a = (0.34 + 0.3 * smoothstep(r - 0.16, r, d) + 0.10 * sin(d * 14.0 - uTime * 3.0)) * k;
  }
  fragColor = vec4(mix(vCol.rgb, vec3(1.0, 0.96, 0.86), hot * 0.45), clamp(a, 0.0, 1.0) * vCol.a * uFaint);
}
"""

    /** A soft dark patch on the ground. It's bent with the land it lies on. */
    val SHADE_VS = """
layout(location = 0) in vec2 aCorner;
layout(location = 1) in vec4 iPos;    // xyz, turn
layout(location = 2) in vec4 iExt;    // half length, half width, how dark
uniform mat4 uViewProj;
uniform float uWarp;
out vec2 vUV;
out float vA;
void main(){
  float c = cos(iPos.w); float s = sin(iPos.w); vec2 q = aCorner * iExt.xy;
  vec3 p = iPos.xyz + vec3(q.x * c - q.y * s, 0.0, q.x * s + q.y * c);
  p.y += 0.6 * sin(p.x * 0.37 * 1.3 + p.z * 0.37 * 1.9) * 0.05 * uWarp;
  vUV = aCorner; vA = iExt.z;
  gl_Position = uViewProj * vec4(p, 1.0);
}
"""
    val SHADE_FS = """
in vec2 vUV;
in float vA;
out vec4 fragColor;
void main(){
  float d = dot(vUV, vUV);
  if (d > 1.0) discard;
  float a = 1.0 - d;
  fragColor = vec4(0.035, 0.03, 0.075, vA * a * (0.55 + 0.45 * a) * 1.35);
}
"""
    val PART_VS = """
layout(location = 0) in vec2 aCorner;
layout(location = 1) in vec4 iPos;    // xyz, size
layout(location = 2) in vec4 iCol;
uniform mat4 uViewProj;
uniform vec3 uRight;
uniform vec3 uUp;
out vec4 vCol;
out vec2 vUV;
out float vSoft;
void main(){
  vec3 p = iPos.xyz + (uRight * aCorner.x + uUp * aCorner.y) * abs(iPos.w);
  vCol = iCol; vUV = aCorner; vSoft = iPos.w < 0.0 ? 1.0 : 0.0;
  gl_Position = uViewProj * vec4(p, 1.0);
}
"""
    val PART_FS = """
in mediump vec4 vCol;
in mediump vec2 vUV;
in mediump float vSoft;
out mediump vec4 fragColor;
void main(){
  if (vSoft < 0.5) { fragColor = vCol; return; }
  mediump float d = 1.0 - dot(vUV, vUV);
  if (d <= 0.0) discard;
  mediump float core = d * d; fragColor = vec4(mix(vCol.rgb, vec3(1.0), core * core * core * 0.55), vCol.a * core);
}
"""

    /** Rain and snow: three drops to a column, falling by themselves. Hidden once they'd be under the ground, the water or a roof. */
    val RAIN_VS = """
layout(location = 0) in float aId;    // which corner of which drop
layout(location = 1) in vec4 iCol;    // x, z, ground, seed
uniform mat4 uViewProj;
uniform vec3 uEye;
uniform vec3 uRight;
uniform float uTime;
uniform float uSnow;
uniform float uSplash;
out vec2 vUV;
out float vA;
void main(){
  int id = int(aId + 0.5); int q = id / 6; int v = id - q * 6;
  vec2 c = vec2((v == 1 || v == 2 || v == 4) ? 1.0 : -1.0, (v == 2 || v == 4 || v == 5) ? 1.0 : -1.0);
  float top = uEye.y + 11.0; float H = 20.0;
  float s = fract(iCol.w * 7.31 + float(q) * 0.333);
  float speed = uSnow > 0.5 ? 1.7 + s * 0.9 : 17.0 + s * 5.0;
  float turn = s + (uTime * speed + top) / H; float n = floor(turn); float y = top - (turn - n) * H;
  vec2 j = fract(vec2(n * 0.618 + iCol.w * 3.1, n * 0.377 + iCol.w * 5.7)) - 0.5;
  vec3 p = vec3(iCol.x + j.x * 0.8, y, iCol.y + j.y * 0.8);
  vUV = c; vA = 1.0; bool gone = y < iCol.z;
  if (uSplash > 0.5) {
    // a small ring where the last drop landed
    float since = (iCol.z - y) / speed;
    gone = q > 0 || since < 0.0 || since > 0.22 || top < iCol.z;
    float k = since / 0.22; p.y = iCol.z + 0.1; p.xz += c * (0.05 + 0.2 * k); vA = 1.0 - k;
  } else if (uSnow > 0.5) {
    p.x += sin(uTime * 0.9 + s * 20.0) * 0.35; p.z += cos(uTime * 0.7 + s * 31.0) * 0.35;
    float d = distance(p, uEye); float w = max(0.035, d * 0.0028);
    p += uRight * c.x * w; p.y += c.y * w; vA = smoothstep(0.6, 1.6, d);
  } else {
    float d = distance(p, uEye); float w = max(0.010, d * 0.0013);
    p += uRight * c.x * w; p.y += c.y * 0.42; vA = smoothstep(0.8, 2.2, d) * (0.65 + 0.35 * s);
  }
  gl_Position = gone ? vec4(2.0, 2.0, 2.0, 1.0) : uViewProj * vec4(p, 1.0);
}
"""
    val RAIN_FS = """
uniform vec4 uColor;
uniform float uSplash;
in vec2 vUV;
in float vA;
out vec4 fragColor;
void main(){
  float a = uSplash > 0.5 ? smoothstep(0.55, 0.8, length(vUV)) * (1.0 - smoothstep(0.85, 1.0, length(vUV))) : 1.0 - abs(vUV.x) * 0.5;
  fragColor = vec4(uColor.rgb, uColor.a * a * vA);
}
"""

    val SKY_VS = """
layout(location = 0) in vec2 aPos;
out vec2 vP;
void main(){ vP = aPos; gl_Position = vec4(aPos, 0.9999, 1.0); }
"""
    private const val LAND = """
uniform sampler2D uRidge;    // the line of the far hills, all the way round: how steeply you'd look up to see over them
uniform vec3 uRise;          // the steepest of them, how much daylight there is where you are, and how soft the line is
uniform vec3 uHaze;
uniform vec3 uLand;          // what distance makes of it
// how much of the sky is clear of the land in this direction
float clearOf(vec3 d){
  float t = d.y * inversesqrt(max(dot(d.xz, d.xz), 1e-5));
  if (t > uRise.x) return 1.0;
  float r = texture(uRidge, vec2(atan(d.z, d.x) * 0.15915494, 0.5)).r;
  return smoothstep(r - uRise.z, r + uRise.z, t);
}
// hills too far off to be more than a shape in the haze: the same color the haze has made of the last land you can see
const vec3 DARK = vec3(0.02, 0.02, 0.03);      // what's behind everything, underground
// deep water has only more of itself behind it
vec3 sea(vec3 d, vec3 c){ return d.y < 0.0 && uBelow.w > 0.0 ? mix(c, uBelow.rgb, uBelow.w * smoothstep(uBelowT, uBelowT * 2.0 + 0.04, -d.y)) : c; }
vec3 farLand(vec3 d){ float s = max(dot(d, uSunDir), 0.0); s *= s; s *= s; float s4 = s * s; s4 *= s4; return uLand + uHaze * (s * 0.16 + s4 * s4 * 0.30); }
"""
    val SKY_FS = """
uniform mat4 uInvVP;
uniform vec3 uZenith;
uniform vec3 uHorizon;
uniform vec4 uBelow;
uniform float uBelowT;    // how steeply you have to look down before it's water that you're looking at
uniform vec3 uSunDir;
uniform float uDaylight;
uniform float uTime;
uniform vec4 uBow;      // the middle of the rainbow, and how bright it is
uniform sampler2D uNoise;
uniform vec4 uCloud;    // how much of the sky they cover, how gray they are, and how far the wind has taken them
""" + LAND + """
in vec2 vP;
out vec4 fragColor;
float h(vec3 p){ return fract(sin(dot(p, vec3(12.9898, 78.233, 37.719))) * 43758.5453); }
float vn(vec3 p){
  vec3 i = floor(p); vec3 f = fract(p); f = f * f * (3.0 - 2.0 * f);
  return mix(mix(mix(h(i), h(i + vec3(1,0,0)), f.x), mix(h(i + vec3(0,1,0)), h(i + vec3(1,1,0)), f.x), f.y),
             mix(mix(h(i + vec3(0,0,1)), h(i + vec3(1,0,1)), f.x), mix(h(i + vec3(0,1,1)), h(i + vec3(1,1,1)), f.x), f.y), f.z);
}
vec3 rotY(vec3 v, float a){ float c = cos(a), s = sin(a); return vec3(c * v.x + s * v.z, v.y, -s * v.x + c * v.z); }
// a lit sphere in the sky: returns (coverage, shade); lit by the light direction L
vec2 orb(vec3 d, vec3 P, float R, vec3 L, out vec3 nrm){
  float b = dot(d, P); float disc = b * b - (1.0 - R * R);
  nrm = vec3(0.0, 1.0, 0.0);
  if (disc < 0.0) return vec2(0.0);
  float t = b - sqrt(disc);
  nrm = normalize(d * t - P);
  float edge = smoothstep(0.0, 0.0004, disc);
  return vec2(edge, max(dot(nrm, L), 0.0));
}
void main(){
  vec4 a = uInvVP * vec4(vP, 1.0, 1.0);
  vec3 d = normalize(a.xyz / a.w);
  float up = clamp(d.y, -1.0, 1.0);
  float night = 1.0 - uDaylight;
  float clr = clearOf(d); vec3 land = farLand(d);
  if (clr <= 0.0) { fragColor = vec4(mix(DARK, sea(d, land), uRise.y), 1.0); return; }
  vec3 c = mix(uHorizon, uZenith, smoothstep(-0.05, 0.6, up));
  c *= mix(vec3(1.0), vec3(0.96, 0.9, 1.1), 0.6);                 // a faintly violet alien sky
  // night: stars and a drifting nebula
  if (uDaylight < 0.7 && up > -0.1) {
    float k = (1.0 - uDaylight / 0.7);
    float n = vn(d * 3.0) * 0.6 + vn(d * 7.0 + 4.0) * 0.4;
    float band = exp(-pow(dot(d, normalize(vec3(0.3, 0.5, 0.81))) * 2.6, 2.0));
    c += mix(vec3(0.35, 0.08, 0.45), vec3(0.05, 0.35, 0.42), vn(d * 2.0 + 9.0)) * smoothstep(0.45, 0.9, n) * band * 0.55 * k;
    vec3 q = floor(d * 160.0);
    float s = h(q);
    if (s > 0.996) c += mix(vec3(0.8, 0.85, 1.0), vec3(1.0, 0.7, 0.6), h(q + 3.0)) * (s - 0.996) * 260.0 * k * (0.6 + 0.4 * sin(uTime * 3.0 + s * 50.0));
  }
  // the great ringed world, always in the north-east sky
  vec3 L = normalize(uSunDir + vec3(0.0, 0.2, 0.0));
  vec3 P = normalize(vec3(0.55, 0.95, -0.72));
  float R = 0.16;
  vec3 pn; vec2 pl = orb(d, P, R, L, pn);
  float b = dot(d, P); float disc = b * b - (1.0 - R * R); float tP = disc > 0.0 ? b - sqrt(disc) : 1e9;
  vec3 N = normalize(vec3(0.2, 0.75, 0.6));
  float vis = mix(0.7, 1.0, night);
  // rings behind the planet
  float dn = dot(d, N);
  float tR = abs(dn) > 1e-4 ? dot(P, N) / dn : -1.0;
  float rr = tR > 0.0 ? length(d * tR - P) / R : 0.0;
  float ringA = (tR > 0.0 && rr > 1.35 && rr < 2.3) ? (0.55 + 0.45 * sin(rr * 38.0)) * smoothstep(1.35, 1.45, rr) * (1.0 - smoothstep(2.15, 2.3, rr)) * (rr > 1.8 && rr < 1.86 ? 0.2 : 1.0) : 0.0;
  vec3 ringC = vec3(0.95, 0.85, 0.68) * (0.55 + 0.45 * max(dot(N, L) * sign(dot(N, -d)) * 0.5 + 0.5, 0.0));
  if (tR > tP) ringA = 0.0;  // hidden behind the planet
  if (pl.x > 0.0) {
    // bands across its latitude
    float lat = dot(pn, N);
    float bands = vn(vec3(lat * 14.0, 0.0, 0.0)) * 0.6 + vn(vec3(lat * 40.0, 3.0, 0.0)) * 0.25 + 0.15 * sin(lat * 60.0);
    vec3 pc = mix(vec3(0.78, 0.58, 0.4), vec3(0.95, 0.86, 0.7), bands);
    pc = mix(pc, vec3(0.75, 0.3, 0.2), smoothstep(0.82, 0.9, vn(pn * 9.0)) * 0.6);
    float sh = mix(0.3 + 0.7 * pl.y, 0.72 + 0.28 * pl.y, uDaylight);
    c = mix(c, mix(pc * sh, c, 0.18 * uDaylight), pl.x);
  }
  c = mix(c, ringC, clamp(ringA * 0.95 * vis, 0.0, 1.0));
  // a small blue-green world far off
  vec2 p2 = orb(d, normalize(vec3(-0.7, 0.3, -0.35)), 0.035, L, pn);
  c = mix(c, mix(vec3(0.2, 0.55, 0.6), vec3(0.6, 0.9, 0.85), vn(pn * 6.0)) * (0.1 + 0.9 * p2.y), p2.x * vis * 0.9);
  // three moons at night, of different sizes
  vec3 M = -uSunDir;
  vec3 m1 = normalize(M + vec3(0.0, 0.15, 0.0));
  vec3 m2 = normalize(rotY(M, 0.9) + vec3(0.0, 0.55, 0.0));
  vec3 m3 = normalize(rotY(M, -0.75) + vec3(0.0, 0.35, 0.0));
  float mv = smoothstep(0.0, 0.5, night) * 0.95 + 0.05;
  vec2 o1 = orb(d, m1, 0.075, uSunDir, pn); c = mix(c, vec3(0.86, 0.88, 0.95) * (0.12 + 0.88 * o1.y) * (0.75 + 0.25 * vn(pn * 12.0)), o1.x * mv);
  vec2 o2 = orb(d, m2, 0.032, uSunDir, pn); c = mix(c, vec3(0.95, 0.55, 0.45) * (0.15 + 0.85 * o2.y), o2.x * mv);
  vec2 o3 = orb(d, m3, 0.018, uSunDir, pn); c = mix(c, vec3(0.6, 0.75, 1.0) * (0.2 + 0.8 * o3.y), o3.x * mv);
  c += vec3(0.5, 0.55, 0.7) * pow(max(dot(d, m1), 0.0), 600.0) * night * 0.4;
  // after rain, across from the sun
  if (uBow.w > 0.01) {
    float k = (acos(clamp(dot(d, uBow.xyz), -1.0, 1.0)) - 0.62) / 0.085;
    if (k > 0.0 && k < 1.0) {
      vec3 rb = clamp(abs(fract(vec3(max(0.0, 0.76 - k * 0.88)) + vec3(0.0, 0.667, 0.333)) * 6.0 - 3.0) - 1.0, 0.0, 1.0);
      c = mix(c, mix(rb, vec3(1.0), 0.25), uBow.w * 0.55 * smoothstep(0.0, 0.25, k) * (1.0 - smoothstep(0.75, 1.0, k)) * smoothstep(-0.12, 0.05, d.y));
    }
  }
  // two suns: a great red sun and a small fierce blue one that trails it
  float sd = dot(d, uSunDir);
  float sunUp = 0.3 + uDaylight;
  c += vec3(1.0, 0.45, 0.25) * pow(max(sd, 0.0), 28.0) * 0.55 * sunUp;
  if (sd > 0.9955) { float lim = smoothstep(0.9955, 0.9995, sd); c = mix(c, mix(vec3(1.0, 0.32, 0.12), vec3(1.0, 0.72, 0.45), lim), 0.97); }
  vec3 s2 = normalize(rotY(uSunDir, 0.42) + vec3(0.0, 0.1, 0.0));
  float sd2 = dot(d, s2);
  c += vec3(0.4, 0.65, 1.0) * pow(max(sd2, 0.0), 300.0) * 0.45 * sunUp;
  if (sd2 > 0.99955) c = vec3(0.92, 0.97, 1.0);
  c += vec3(1.0, 0.45, 0.25) * pow(max(sd, 0.0), 4.0) * 0.16 * sunUp * (1.0 - smoothstep(0.0, 0.5, up));
  // clouds: a painted sheet a long way up, bright on the sun's side
  if (d.y > 0.01 && uCloud.x > 0.01) {
    vec2 q = d.xz / (d.y + 0.17);
    float n = texture(uNoise, q * 0.105 + uCloud.zw).r * 0.60 + texture(uNoise, q * 0.29 + uCloud.zw * 1.7).r * 0.29 + texture(uNoise, q * 0.77 - uCloud.zw).r * 0.11;
    float at = 1.0 - uCloud.x;
    float cov = smoothstep(at, at + 0.2, n) * smoothstep(0.01, 0.15, d.y);
    if (cov > 0.0) {
      float n2 = texture(uNoise, (q + uSunDir.xz * 0.55) * 0.105 + uCloud.zw).r;
      float lit = clamp(0.62 + (n - n2) * 1.9 - (n - at) * 0.55, 0.15, 1.0);
      vec3 dayc = mix(vec3(0.62, 0.66, 0.78), vec3(1.06, 1.03, 0.99), lit) * mix(1.0, 0.56, uCloud.y);
      dayc = mix(dayc, uHorizon * 1.15 + vec3(0.12, 0.03, 0.0) * lit, clamp(1.0 - uDaylight * 1.15, 0.0, 1.0) * 0.8 + 0.12);
      dayc += vec3(1.0, 0.5, 0.28) * pow(max(sd, 0.0), 5.0) * 0.5 * sunUp * (1.0 - uCloud.y);
      c = mix(c, dayc * (0.22 + 0.78 * smoothstep(0.0, 0.6, uDaylight)) + vec3(0.02, 0.022, 0.035), cov * 0.92);
    }
  }
  fragColor = vec4(mix(DARK, sea(d, mix(land, c, clr)), uRise.y), 1.0);
}
"""

    private const val NOISE = """
float h(vec3 p){ p = fract(p * 0.1031); p += dot(p, p.zyx + 31.32); return fract((p.x + p.y) * p.z); }
float vn(vec3 p){
  vec3 i = floor(p); vec3 f = fract(p); f = f * f * (3.0 - 2.0 * f);
  return mix(mix(mix(h(i), h(i + vec3(1.0,0.0,0.0)), f.x), mix(h(i + vec3(0.0,1.0,0.0)), h(i + vec3(1.0,1.0,0.0)), f.x), f.y),
             mix(mix(h(i + vec3(0.0,0.0,1.0)), h(i + vec3(1.0,0.0,1.0)), f.x), mix(h(i + vec3(0.0,1.0,1.0)), h(i + vec3(1.0,1.0,1.0)), f.x), f.y), f.z);
}
vec3 rotY(vec3 v, float a){ float c = cos(a), s = sin(a); return vec3(c * v.x + s * v.z, v.y, -s * v.x + c * v.z); }
"""

    /** The sky over another world: its own colors, its own sun, whatever hangs over it, and stars at noon where there's no air. */
    val ALIEN_SKY_FS = NOISE + """
uniform mat4 uInvVP;
uniform vec3 uZenith;
uniform vec3 uHorizon;
uniform vec4 uBelow;
uniform float uBelowT;    // how steeply you have to look down before it's water that you're looking at
uniform vec3 uSunDir;
uniform vec3 uSunCol;
uniform float uSunSize;     // cosine of its edge
uniform float uTwin;
uniform float uStars;
uniform float uTime;
uniform vec4 uBig;          // where the great body hangs, and how wide (0: none)
uniform vec3 uBigA;
uniform vec3 uBigB;
uniform float uBigRing;
uniform vec4 uMoon;
uniform vec4 uMoon2;
uniform vec3 uMoonCol;
uniform vec3 uRing;         // the world's own ring, as an arch across the sky (0: none)
uniform vec4 uAurora;
""" + LAND + """
in vec2 vP;
out vec4 fragColor;
vec2 orb(vec3 d, vec3 P, float R, vec3 L, out vec3 n){
  float b = dot(d, P); float disc = b * b - (1.0 - R * R);
  n = vec3(0.0, 1.0, 0.0);
  if (disc < 0.0) return vec2(0.0);
  n = normalize(d * (b - sqrt(disc)) - P);
  return vec2(smoothstep(0.0, 0.0005, disc), max(dot(n, L), 0.0));
}
void main(){
  vec4 a = uInvVP * vec4(vP, 1.0, 1.0);
  vec3 d = normalize(a.xyz / a.w);
  float up = d.y;
  float clr = clearOf(d); vec3 land = farLand(d);
  if (clr <= 0.0) { fragColor = vec4(mix(DARK, sea(d, land), uRise.y), 1.0); return; }
  vec3 c = mix(uHorizon, uZenith, smoothstep(-0.05, 0.6, up));
  if (uStars > 0.02) {
    float n = vn(d * 3.0) * 0.6 + vn(d * 7.0 + 4.0) * 0.4;
    float q0 = dot(d, vec3(0.3, 0.5, 0.81)) * 2.4;
    c += mix(vec3(0.3, 0.1, 0.45), vec3(0.08, 0.3, 0.42), vn(d * 2.0 + 9.0)) * smoothstep(0.42, 0.9, n) * exp(-q0 * q0) * 0.6 * uStars;
    vec3 q = floor(d * 170.0); float s = h(q);
    if (s > 0.995) c += mix(vec3(0.8, 0.86, 1.0), vec3(1.0, 0.76, 0.6), h(q + 3.0)) * (s - 0.995) * 210.0 * uStars;
  }
  if (uAurora.w > 0.01 && up > 0.05) {
    float w = vn(vec3(d.x * 5.0 + uTime * 0.05, d.z * 5.0, uTime * 0.06)); float b = smoothstep(0.42, 0.55, w) * (1.0 - smoothstep(0.55, 0.75, w));
    c += uAurora.rgb * b * uAurora.w * smoothstep(0.05, 0.3, up) * (0.6 + 0.4 * vn(vec3(d.x * 26.0, uTime * 0.3, d.z * 26.0)));
  }
  float sd = dot(d, uSunDir);
  c += uSunCol * (pow(max(sd, 0.0), 40.0) * 0.4 + pow(max(sd, 0.0), 400.0) * 0.5) * smoothstep(-0.25, 0.1, uSunDir.y);
  if (sd > uSunSize) c = mix(uSunCol, vec3(1.0), 0.55 * smoothstep(uSunSize, 1.0, sd));
  if (uTwin > 0.5) { float s2 = dot(d, normalize(rotY(uSunDir, 0.36) + vec3(0.0, 0.08, 0.0))); c += vec3(0.4, 0.6, 1.0) * pow(max(s2, 0.0), 300.0) * 0.4; if (s2 > 0.9995) c = vec3(0.92, 0.97, 1.0); }
  vec3 n;
  if (uRing.x + uRing.y + uRing.z > 0.5) {
    float w = dot(d, normalize(uRing)); float aw = abs(w - 0.12);
    if (aw < 0.11 && up > 0.0) { float st = vn(vec3(w * 150.0, 1.0, 2.0)) * 0.7 + 0.3 * vn(vec3(w * 420.0, 5.0, 2.0)); c = mix(c, mix(uBigA, vec3(1.0, 0.95, 0.88), 0.5), smoothstep(0.11, 0.085, aw) * st * 0.6 * smoothstep(0.0, 0.15, up)); }
  }
  if (uMoon.w > 0.0) { vec2 o = orb(d, uMoon.xyz, uMoon.w, uSunDir, n); c = mix(c, uMoonCol * (0.1 + 0.9 * o.y) * (0.7 + 0.3 * vn(n * 11.0)), o.x * 0.95); }
  if (uMoon2.w > 0.0) { vec2 o = orb(d, uMoon2.xyz, uMoon2.w, uSunDir, n); c = mix(c, uMoonCol.zxy * (0.12 + 0.88 * o.y), o.x * 0.95); }
  if (uBig.w > 0.0) {
    vec2 o = orb(d, uBig.xyz, uBig.w, uSunDir, n);
    vec3 N = normalize(vec3(0.25, 0.8, 0.5)); float dn = dot(d, N); float tR = abs(dn) > 0.0001 ? dot(uBig.xyz, N) / dn : -1.0;
    if (o.x > 0.0) { float k = uBigRing > 0.5 ? vn(vec3(dot(n, N) * 13.0, 0.0, 0.0)) * 0.7 + 0.3 * vn(vec3(dot(n, N) * 37.0, 3.0, 0.0)) : smoothstep(0.44, 0.58, vn(n * 3.0 + 7.0) * 0.65 + vn(n * 8.0) * 0.35);
      vec3 pc = mix(uBigB, uBigA, k); if (uBigRing < 0.5) pc = mix(pc, vec3(1.0), smoothstep(0.55, 0.75, vn(n * 5.0 + vec3(uTime * 0.01, 0.0, 3.0))) * 0.7);
      c = mix(c, pc * (0.17 + 0.95 * o.y), o.x); }
    if (uBigRing > 0.5 && tR > 0.0) { float rr = length(d * tR - uBig.xyz) / uBig.w; float bb = dot(d, uBig.xyz); float dsc = bb * bb - (1.0 - uBig.w * uBig.w); float tP = dsc > 0.0 ? bb - sqrt(dsc) : 1e9;
      if (rr > 1.35 && rr < 2.3 && tR < tP) c = mix(c, mix(uBigA, vec3(1.0, 0.94, 0.84), 0.6), (0.55 + 0.4 * sin(rr * 38.0)) * smoothstep(1.35, 1.45, rr) * (1.0 - smoothstep(2.15, 2.3, rr))); }
  }
  fragColor = vec4(mix(DARK, sea(d, mix(land, c, clr)), uRise.y), 1.0);
}
"""

    /** Between the worlds: stars without number, a nebula, and the long bright river of the galaxy. */
    val SPACE_FS = NOISE + """
uniform mat4 uInvVP;
uniform sampler2D uSky;     // the nebula and the river of stars, painted once for each system
uniform vec3 uNeb;
uniform float uTime;
uniform float uWarp;
in vec2 vP;
out vec4 fragColor;
void main(){
  vec4 a = uInvVP * vec4(vP, 1.0, 1.0);
  vec3 d = normalize(a.xyz / a.w);
  vec3 c = texture(uSky, vec2(atan(d.z, d.x) / 6.28318 + 0.5, acos(clamp(d.y, -1.0, 1.0)) / 3.14159)).rgb;
  float q0 = dot(d, vec3(0.28, 0.83, -0.48)) * 2.6; float band = exp(-q0 * q0);
  vec3 q = floor(d * 150.0); float s = h(q);
  if (s > 0.994) c += mix(vec3(0.75, 0.85, 1.0), vec3(1.0, 0.75, 0.55), h(q + 3.0)) * (s - 0.994) * 190.0 * (0.8 + 0.2 * sin(uTime * 2.0 + s * 900.0));
  q = floor(d * 330.0); s = h(q + 5.0);
  if (s > 0.99 - band * 0.02) c += vec3(0.75, 0.78, 0.95) * 0.35 * h(q + 1.0);
  if (uWarp > 0.01) {
    float r = length(vP); float an = atan(vP.y, vP.x) * 24.0; float id = floor(an); float k = h(vec3(id, 1.0, 2.0));
    float st = fract(k * 7.0 - uTime * (1.2 + k * 1.6) + r * 0.0); float ln = smoothstep(0.0, 0.25, r - st * 1.4) * (1.0 - smoothstep(0.25, 0.75, r - st * 1.4)) * (1.0 - abs(fract(an) - 0.5) * 2.0);
    c = mix(c, c * 0.3 + mix(vec3(0.35, 0.6, 1.0), vec3(1.0, 0.8, 1.0), k) * ln * 1.3 + uNeb * 0.7 * (1.0 - r * 0.5) + vec3(0.7, 0.85, 1.0) * exp(-r * 9.0), uWarp);
  }
  fragColor = vec4(c, 1.0);
}
"""

    /** A flat card in space, on which a world, a sun or something stranger is painted. */
    val CARD_VS = """
layout(location = 0) in vec2 aPos;
uniform mat4 uViewProj;
uniform vec3 uC;
uniform vec3 uRight;
uniform vec3 uUp;
uniform float uHalf;
out vec3 vWP;
out vec2 vUV;
void main(){ vWP = uC + (uRight * aPos.x + uUp * aPos.y) * uHalf; vUV = aPos; gl_Position = uViewProj * vec4(vWP, 1.0); }
"""
    val WORLD_FS = NOISE + """
uniform vec3 uCam;
uniform vec3 uC;
uniform float uR;
uniform vec3 uA;
uniform vec3 uB;
uniform vec3 uAtm;
uniform vec3 uSunCol;
uniform float uKind;
uniform float uSeed;
uniform float uSpin;
uniform float uLights;
in vec3 vWP;
in vec2 vUV;
out vec4 fragColor;
void main(){
  vec3 dir = normalize(vWP - uCam);
  vec3 oc = (uCam - uC) / uR;
  float b = dot(oc, dir); float cc = dot(oc, oc); float disc = b * b - cc + 1.0;
  vec3 L = normalize(-uC);
  if (disc < 0.0) {
    float m = sqrt(max(cc - b * b, 0.0)) - 1.0; vec3 e = normalize(oc - dir * b);
    float g = exp(-m * 16.0) * clamp(dot(e, L) * 0.7 + 0.45, 0.0, 1.0);
    vec2 ed = abs(vUV); fragColor = vec4(uAtm * g * (1.0 - smoothstep(0.8, 1.0, max(ed.x, ed.y))), 0.0); return;
  }
  vec3 n = normalize(oc + dir * (-b - sqrt(disc)));
  vec3 q = rotY(n, uSpin) + vec3(uSeed);
  float lat = n.y;
  float f = vn(q * 2.6) * 0.55 + vn(q * 6.1) * 0.3 + vn(q * 14.0) * 0.15;
  vec3 c = mix(uB, uA, smoothstep(0.42, 0.58, f)); vec3 em = vec3(0.0); float spec = 0.0;
  float cloud = 0.0;
  if (uKind < 0.5) { float land = smoothstep(0.5, 0.53, f); c = mix(vec3(0.05, 0.2, 0.46), mix(vec3(0.2, 0.42, 0.16), vec3(0.5, 0.44, 0.26), vn(q * 9.0)), land); c = mix(c, vec3(0.95), smoothstep(0.78, 0.86, abs(lat) + f * 0.1)); spec = 1.0 - land; cloud = 0.75; }
  else if (uKind < 1.5) { float cr = vn(q * 9.0); c = mix(uB, uA, f) * (0.72 + 0.5 * smoothstep(0.3, 0.36, cr) - 0.22 * smoothstep(0.36, 0.45, cr)); }
  else if (uKind < 2.5) { float k = abs(vn(q * 5.0) - 0.5); c = mix(vec3(0.14, 0.09, 0.08), uA, f * 0.7); em = vec3(1.0, 0.36, 0.08) * smoothstep(0.05, 0.0, k) * smoothstep(0.35, 0.6, f); cloud = 0.25; }
  else if (uKind < 3.5) { float k = vn(q * 18.0); c = mix(uB, uA, smoothstep(0.4, 0.6, f)) * (0.75 + 0.5 * k); em = uB * smoothstep(0.78, 0.9, k) * 0.5; }
  else if (uKind < 4.5) { float k = vn(q * 11.0); c = mix(c, uB * 1.25, smoothstep(0.62, 0.7, k)); cloud = 0.35; }
  else if (uKind < 5.5) { float k = abs(vn(q * 4.0) - 0.5); c = mix(uA, uB, smoothstep(0.06, 0.0, k) * 0.9 + (1.0 - f) * 0.25); }
  else if (uKind < 6.5) { c = mix(uB, uA, f); c = mix(c, vec3(0.75, 0.7, 0.45), smoothstep(0.68, 0.72, f)); spec = 1.0; cloud = 0.7; }
  else if (uKind < 7.5) { float w = lat * 9.0 + vn(q * 3.0) * 1.3; c = mix(uB, uA, vn(vec3(w, uSeed, 0.0)) * 0.75 + 0.25 * vn(vec3(w * 3.1, 2.0, uSeed))); c = mix(c, vec3(1.0, 0.85, 0.7), smoothstep(0.72, 0.8, vn(q * vec3(3.0, 9.0, 3.0))) * 0.5); }
  else if (uKind < 8.5) { vec3 gq = abs(fract(q * 7.0) - 0.5); float ln = smoothstep(0.44, 0.49, max(gq.x, max(gq.y, gq.z))); c = mix(c, uB * 0.6, ln); em = vec3(0.4, 0.9, 1.0) * ln * step(0.62, vn(floor(q * 7.0))) * 0.6; }
  else if (uKind < 9.5) { vec3 gq = floor(rotY(n, uSpin) * 6.0 + 20.0); float ck = mod(gq.x + gq.y + gq.z, 2.0); c = mix(uB, uA, ck); }
  else { float k = dot(n, -dir); c = mix(vec3(0.95, 0.9, 0.86), uA, smoothstep(0.35, 0.75, f)); c = mix(c, vec3(0.7, 0.15, 0.15), smoothstep(0.03, 0.0, abs(vn(q * 5.0) - 0.5)) * 0.6);
    if (k > 0.86) c = mix(uB, uB * 1.8, vn(vec3(k * 60.0, 3.0, 1.0))); if (k > 0.955) c = vec3(0.02, 0.01, 0.02); if (k > 0.86) em = c * 0.18; }
  if (cloud > 0.0) { float w = smoothstep(0.5, 0.68, vn(rotY(n, uSpin * 1.4) * vec3(3.2, 5.5, 3.2) + 5.0) * 0.65 + vn(rotY(n, uSpin * 1.4) * 9.0) * 0.35); c = mix(c, vec3(0.97), w * cloud); em *= 1.0 - w * cloud; spec *= 1.0 - w; }
  float df = dot(n, L); float lt = clamp(df * 1.15 + 0.05, 0.0, 1.0);
  vec3 col = c * uSunCol * (lt * 1.1 + 0.05) + c * vec3(0.02, 0.03, 0.06) * uLights + em;
  if (uLights > 0.5) col += vec3(1.0, 0.78, 0.42) * step(0.86, h(floor(q * 46.0))) * smoothstep(0.5, 0.6, vn(q * 7.0)) * smoothstep(0.05, -0.15, df) * 0.9;
  if (spec > 0.0) col += uSunCol * pow(max(dot(reflect(dir, n), L), 0.0), 40.0) * 0.55 * spec;
  float rim = pow(1.0 - max(dot(n, -dir), 0.0), 3.0);
  col += uAtm * rim * clamp(df + 0.35, 0.0, 1.0) * 0.95;
  fragColor = vec4(col, 1.0);
}
"""
    /** The ring of a ringed world, lying flat in its own plane. */
    val RING_FS = NOISE + """
uniform vec3 uCam;
uniform vec3 uC;
uniform float uR;
uniform float uWide;
uniform vec3 uA;
in vec3 vWP;
in vec2 vUV;
out vec4 fragColor;
void main(){
  float r = length(vUV) * uWide;
  if (r < 1.35 || r > uWide) discard;
  vec3 v = vWP - uCam; float l = length(v); vec3 dir = v / l; vec3 oc = (uCam - uC) / uR;
  float b = dot(oc, dir); float disc = b * b - dot(oc, oc) + 1.0;
  if (disc > 0.0 && (-b - sqrt(disc)) * uR < l && b < 0.0) discard;
  float k = vn(vec3(r * 26.0, 1.0, 4.0)) * 0.7 + 0.3 * vn(vec3(r * 80.0, 2.0, 1.0));
  // the world's shadow falls across it
  vec3 L = normalize(-uC); vec3 p = (vWP - uC) / uR; float al = dot(p, L); float sh = (al < 0.0 && length(p - L * al) < 1.0) ? 0.12 : 1.0;
  float a = smoothstep(1.35, 1.45, r) * (1.0 - smoothstep(uWide - 0.15, uWide, r)) * (0.25 + 0.75 * k) * (r > 1.86 && r < 1.92 ? 0.15 : 1.0);
  fragColor = vec4(mix(uA, vec3(1.0, 0.95, 0.86), 0.55) * sh * a, a * 0.9);
}
"""
    val SUN_FS = NOISE + """
uniform vec3 uSunCol;
uniform float uTime;
uniform float uBeam;
in vec3 vWP;
in vec2 vUV;
out vec4 fragColor;
void main(){
  vec2 p = vUV * 5.0; float r = length(p); vec2 u = p / max(r, 0.001);
  float g = 0.16 / max(r * r * 0.32, 0.05) * (1.0 - smoothstep(2.5, 5.0, r));
  g *= 0.82 + 0.36 * vn(vec3(u * 4.0, uTime * 0.15 + r * 0.4));
  vec3 c = uSunCol * g; float a = 0.0;
  if (r < 1.0) { float z = sqrt(1.0 - r * r); vec3 n = vec3(p, z); float s = vn(n * 6.0 + vec3(0.0, uTime * 0.12, uTime * 0.05)) * 0.6 + vn(n * 14.0 - uTime * 0.1) * 0.4; c = mix(uSunCol * 0.85, vec3(1.0), z * 0.75) * (0.82 + 0.36 * s); a = smoothstep(1.0, 0.97, r); c = mix(uSunCol * g, c, a); }
  if (uBeam > 0.5) { vec2 q = vec2(p.x * cos(uTime * 1.5) + p.y * sin(uTime * 1.5), -p.x * sin(uTime * 1.5) + p.y * cos(uTime * 1.5)); c += vec3(0.6, 0.85, 1.0) * exp(-abs(q.y) * (9.0 - min(abs(q.x), 4.0) * 1.2)) * (1.0 - smoothstep(3.0, 5.0, r)); }
  fragColor = vec4(c, a);
}
"""
    /** A knot in the sky: everything falls in, and the light goes round and round. */
    val HOLE_FS = NOISE + """
uniform float uTime;
in vec3 vWP;
in vec2 vUV;
out vec4 fragColor;
vec4 disk(vec2 p, float t){
  float r = length(p); if (r < 1.5 || r > 4.7) return vec4(0.0);
  float an = atan(p.y, p.x) + 6.0 / r + t * 0.35; float k = vn(vec3(cos(an) * 3.0, sin(an) * 3.0, r * 5.0 - t * 0.2)) * 0.65 + vn(vec3(cos(an) * 9.0, sin(an) * 9.0, r * 11.0)) * 0.35;
  vec3 c = mix(vec3(1.0, 0.95, 0.85), vec3(1.0, 0.45, 0.12), smoothstep(1.5, 3.2, r)); c = mix(c, vec3(0.5, 0.12, 0.35), smoothstep(3.0, 4.7, r));
  float a = smoothstep(1.5, 1.75, r) * (1.0 - smoothstep(3.4, 4.7, r)) * (0.25 + 0.95 * k) * (1.15 - 0.45 * p.x / r);
  return vec4(c * a * 1.25, clamp(a, 0.0, 1.0) * 0.85);
}
void main(){
  vec2 p = vUV * 5.0; p = vec2(p.x * 0.97 + p.y * 0.24, -p.x * 0.24 + p.y * 0.97); float r = length(p);
  vec4 o = vec4(0.0);
  // the far side of the disk, bent up and over
  float r2 = 1.0 + (r - 1.0) * 2.4; vec2 q = r > 1.0 ? p / max(r, 0.01) * r2 : vec2(0.0); vec4 back = disk(vec2(q.x, q.y), uTime); if (r > 1.0) o = back * 0.75;
  vec4 flat0 = disk(vec2(p.x, p.y * 4.6), uTime);
  if (r < 1.02) o = vec4(0.0, 0.0, 0.0, 1.0);
  float ph = exp(-abs(r - 1.07) * 26.0); o.rgb += vec3(1.0, 0.86, 0.62) * ph * 1.1;
  if (p.y < 0.0 || r > 1.02) o = vec4(flat0.rgb + o.rgb * (1.0 - flat0.a), flat0.a + o.a * (1.0 - flat0.a));
  o.rgb += vec3(0.9, 0.5, 0.25) * 0.05 / max(r * r * 0.2, 0.1) * (1.0 - smoothstep(2.5, 5.0, r)) * step(1.0, r);
  fragColor = o;
}
"""

    val LINE_VS = """
layout(location = 0) in vec3 aPos;
uniform mat4 uViewProj;
uniform vec3 uOffset;
uniform vec3 uScale;
void main(){ gl_Position = uViewProj * vec4(aPos * uScale * 1.004 - 0.002 + uOffset, 1.0); }
"""
    val LINE_FS = """
uniform vec4 uColor;
out vec4 fragColor;
void main(){ fragColor = uColor; }
"""

    val BLIT_VS = """
layout(location = 0) in vec2 aPos;
out vec2 vUV;
void main(){ vUV = aPos * 0.5 + 0.5; gl_Position = vec4(aPos, 0.0, 1.0); }
"""
    /** Only what's bright, small and soft: the start of the glow. */
    val BRIGHT_FS = """
uniform sampler2D uTex;
uniform vec2 uStep;
in vec2 vUV;
out mediump vec4 fragColor;
void main(){
  mediump vec3 c = (texture(uTex, vUV + uStep * vec2(-1.0, -1.0)).rgb + texture(uTex, vUV + uStep * vec2(1.0, -1.0)).rgb + texture(uTex, vUV + uStep * vec2(-1.0, 1.0)).rgb + texture(uTex, vUV + uStep * vec2(1.0, 1.0)).rgb) * 0.25;
  mediump float l = max(c.r, max(c.g, c.b)); mediump float k = smoothstep(0.76, 1.0, l);
  fragColor = vec4(c * k, 1.0);
}
"""
    val BLUR_FS = """
uniform sampler2D uTex;
uniform vec2 uStep;
in vec2 vUV;
out mediump vec4 fragColor;
void main(){
  mediump vec3 c = texture(uTex, vUV).rgb * 0.29;
  c += (texture(uTex, vUV + uStep * 1.4).rgb + texture(uTex, vUV - uStep * 1.4).rgb) * 0.25;
  c += (texture(uTex, vUV + uStep * 3.3).rgb + texture(uTex, vUV - uStep * 3.3).rgb) * 0.105;
  fragColor = vec4(c, 1.0);
}
"""
    val BLIT_FS = """
uniform sampler2D uTex;
uniform sampler2D uGlowTex;
uniform float uGlow;
uniform float uHurt;
uniform float uWater;
uniform float uSoft;
uniform float uRed;
in vec2 vUV;
out vec4 fragColor;
void main(){
  vec3 c = texture(uTex, vUV).rgb;
  if (uGlow > 0.0) { vec3 b = texture(uGlowTex, vUV).rgb * uGlow; c = c + b * (1.0 - c * 0.6); }
  // soft style: dusky violet shadows, warm amber light, a little richer color - a storybook dusk rather than daylight plastic
  float l = dot(c, vec3(0.299, 0.587, 0.114));
  vec3 tint = mix(vec3(0.9, 0.88, 1.1), vec3(1.07, 1.0, 0.9), smoothstep(0.15, 0.75, l));
  vec3 g = mix(vec3(l), c * tint, 1.12);
  g = g * 0.95 + vec3(0.026, 0.021, 0.04);
  g = mix(g, g * g * (3.0 - 2.0 * g), 0.20 * smoothstep(0.10, 0.45, l));          // a little more depth between dark and light, but never at the cost of the dark
  c = mix(c, g, uSoft);
  vec2 q = vUV - 0.5;
  float vig = 1.0 - dot(q, q) * 0.9;
  c *= vig;
  c = mix(c, vec3(l * 1.25, l * 0.42, l * 0.40) + vec3(0.035, 0.0, 0.004), uRed * 0.55);
  c = mix(c, vec3(0.6, 0.05, 0.05), uHurt * (0.3 + dot(q, q) * 1.6));
  c = mix(c, c * vec3(0.35, 0.55, 0.9), uWater);
  fragColor = vec4(c, 1.0);
}
"""
}
