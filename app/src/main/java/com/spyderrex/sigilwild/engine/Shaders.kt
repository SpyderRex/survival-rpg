package com.spyderrex.sigilwild.engine

/** GLSL ES 3.00 shaders. Kept simple and cheap for entry-level phones. */
object Shaders {
    const val ES_HEADER = "#version 300 es\nprecision highp float;\nprecision highp int;\nprecision mediump sampler2D;\n"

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
uniform float uCutY;        // cutaway height (underground, zoomed out)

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
vec3 fogged(vec3 c, vec3 wp){
  float d = length(wp - uCam);
  float f = smoothstep(uFog.x, uFog.y, d);
  return mix(c, uFogCol, f);
}
"""

    val CHUNK_VS = """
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
out float vFade;
out vec3 vTint;
out float vSnowK;
out vec2 vUV;
out float vShade;
out float vSky;
out float vBlk;
out vec3 vWP;
void main(){
  vec3 p = (vec3(aPos.xyz) - 64.0) / 16.0 + uChunk;
  // soft style: a slow, gentle warp of space so no line in the world is perfectly straight
  if (uWarp > 0.0) {
    vec3 q = p * 0.37;
    p += vec3(sin(q.z * 1.7 + q.y * 0.9) + 0.5 * sin(q.x * 2.3 + q.z * 0.7), 0.6 * sin(q.x * 1.3 + q.z * 1.9), sin(q.x * 1.9 + q.y * 1.1) + 0.5 * sin(q.z * 2.1 + q.x * 0.8)) * vec3(0.09, 0.05, 0.09) * uWarp;
  }
  uint tile = aPos.w & 255u;
  uint du = (aPos.w >> 8u) & 15u; uint dv = aPos.w >> 12u;     // how much of the tile this face shows, in sixteenths (0: all of it)
  uint corner = aInfo.x & 3u;
  uint nrm = (aInfo.x >> 2u) & 7u;
  vFade = float(aInfo.x >> 5u);      // 0 land, 1 fades when in the way, 2 only when right in the way (trunks)
  vec2 cuv = corner == 0u ? vec2(0.0, 1.0) : corner == 1u ? vec2(1.0, 1.0) : corner == 2u ? vec2(1.0, 0.0) : vec2(0.0, 0.0);
  if (du > 0u) cuv.x *= float(du) / 16.0;
  if (dv > 0u) cuv.y *= float(dv) / 16.0;
  // plants sway at the top
  if (nrm == 6u && corner >= 2u) { p.x += sin(uTime * 1.7 + p.x * 0.9 + p.z * 0.7) * 0.06; p.z += cos(uTime * 1.3 + p.x * 0.6) * 0.05; }
  // water surface breathes
  if (tile == 5u && nrm == 2u) p.y += sin(uTime * 1.2 + p.x * 0.8 + p.z * 0.6) * 0.04 - 0.04;
  float tx = float(tile % 16u); float ty = float(tile / 16u);
  vUV = (vec2(tx, ty) + 0.02 + cuv * 0.96) / vec2(16.0, 16.0);
  float sh = nrm == 2u ? 1.0 : nrm == 3u ? 0.55 : (nrm == 0u || nrm == 1u) ? 0.8 : nrm == 6u ? 0.92 : 0.68;
  float ao = 0.42 + 0.58 * float(aInfo.y) / 3.0;
  vShade = sh * ao;
  vSky = float(aInfo.z) / 15.0;
  vBlk = float(aInfo.w) / 15.0;
  vWP = p;
  // seasons: leaves turn and grass browns; winter lays snow on open grass
  vTint = vec3(1.0); vSnowK = 0.0;
  if (tile == 8u) vTint = uLeafTint;
  else if (tile == 0u || tile == 43u || tile == 1u) { vTint = uGrassTint; if (tile == 0u && nrm == 2u) vSnowK = uSnow * vSky; }
  // every other world washes its own colors over stone, soil, sea and leaf
  else if (tile == 3u || tile == 10u || tile == 13u || tile == 12u || tile == 70u || tile == 139u || tile == 87u || tile == 88u) vTint = uRockTint;
  else if (tile == 2u || tile == 4u || tile == 61u || tile == 126u || tile == 134u || tile == 135u || tile == 86u || tile == 15u || tile == 17u) vTint = uSoilTint;
  else if (tile == 5u) vTint = uWaterTint;
  else if (tile == 128u || tile == 56u || tile == 95u || tile == 125u || tile == 127u || tile == 90u) vTint = uLeafTint2;
  gl_Position = uViewProj * vec4(p, 1.0);
}
"""

    val CHUNK_FS = LIGHT + """
uniform sampler2D uAtlas;
uniform float uTrans;
in vec2 vUV;
in float vShade;
in float vSky;
in float vBlk;
in vec3 vWP;
in vec3 vTint;
in float vSnowK;
in float vFade;
uniform vec4 uSee;          // the player's chest, and how wide to clear the view around it
out vec4 fragColor;
void main(){
  if (vWP.y > uCutY) discard;
  // trees, plants and roofs between the camera and you melt away, so you can always see yourself
  if (vFade > 0.5 && uSee.w > 0.0 && vWP.y > uSee.y - 1.2) {
    vec3 a = uSee.xyz - uCam; float L = max(length(a), 0.01); vec3 dir = a / L;
    vec3 v = vWP - uCam; float along = dot(v, dir);
    float keep = 1.0;
    if (along < L - 0.6) { float R = (vFade > 1.5 ? 0.9 : uSee.w) * (0.6 + 0.4 * clamp(along / L, 0.0, 1.0)); keep = smoothstep(R * 0.75, R, length(v - dir * along)); }
    keep = min(keep, smoothstep(1.3, 2.4, length(v)));
    if (keep < 0.999 && keep <= fract(52.9829189 * fract(dot(gl_FragCoord.xy, vec2(0.06711056, 0.00583715))))) discard;
  }
  vec4 t = texture(uAtlas, vUV);
  if (uTrans < 0.5 && t.a < 0.5) discard;
  t.rgb = mix(t.rgb * vTint, vec3(0.92, 0.94, 0.98), vSnowK);
  float s = vSky * vSky;
  vec3 sky = uSunLight * s;
  float b = pow(vBlk, 1.35);
  vec3 torch = vec3(1.0, 0.76, 0.48) * b * 1.15;
  vec3 L = max(sky, torch) + vec3(0.07, 0.072, 0.09) + dynLight(vWP);
  vec3 c = t.rgb * L * vShade * uBright;
  fragColor = vec4(fogged(c, vWP), uTrans > 0.5 ? t.a : 1.0);
}
"""

    /** Boxes for creatures and the player. */
    val BOX_VS = """
layout(location = 0) in vec3 aPos;
layout(location = 1) in vec3 aNrm;
layout(location = 2) in vec4 iPos;    // center, yaw
layout(location = 3) in vec4 iHalf;   // half size, swing
layout(location = 4) in vec4 iCol;    // rgb, light
layout(location = 5) in vec4 iExt;    // emissive, roll, scale, unused
uniform mat4 uViewProj;
out vec3 vCol;
out vec3 vN;
out float vLight;
out float vEmis;
out vec3 vWP;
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
  vec3 w = vec3(v.x * c - v.z * s, v.y, v.x * s + v.z * c);
  vN = vec3(n.x * c - n.z * s, n.y, n.x * s + n.z * c);
  vWP = iPos.xyz + w;
  vCol = iCol.rgb; vLight = iCol.a; vEmis = iExt.x;
  gl_Position = uViewProj * vec4(vWP, 1.0);
}
"""

    val BOX_FS = LIGHT + """
uniform vec3 uSunDir;
in vec3 vCol;
in vec3 vN;
in float vLight;
in float vEmis;
in vec3 vWP;
out vec4 fragColor;
void main(){
  if (vWP.y > uCutY + 0.5) discard;
  vec3 n = normalize(vN);
  float dir = 0.62 + 0.38 * max(dot(n, uSunDir), 0.0);
  float side = n.y > 0.5 ? 1.0 : n.y < -0.5 ? 0.6 : (abs(n.x) > abs(n.z) ? 0.82 : 0.7);
  vec3 L = vec3(vLight) * mix(vec3(1.0), uSunLight / max(max(uSunLight.r, uSunLight.g), max(uSunLight.b, 0.05)), 0.5) + vec3(0.04) + dynLight(vWP);
  vec3 c = vCol * L * side * dir * uBright;
  c = mix(c, vCol * 1.4, vEmis);
  fragColor = vec4(fogged(c, vWP), 1.0);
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
void main(){
  vec3 p = iPos.xyz + (uRight * aCorner.x + uUp * aCorner.y) * iPos.w;
  vCol = iCol; vUV = aCorner;
  gl_Position = uViewProj * vec4(p, 1.0);
}
"""
    val PART_FS = """
in vec4 vCol;
in vec2 vUV;
out vec4 fragColor;
void main(){
  float d = max(abs(vUV.x), abs(vUV.y));
  if (d > 1.0) discard;
  fragColor = vCol;
}
"""

    val SKY_VS = """
layout(location = 0) in vec2 aPos;
out vec2 vP;
void main(){ vP = aPos; gl_Position = vec4(aPos, 0.9999, 1.0); }
"""
    val SKY_FS = """
uniform mat4 uInvVP;
uniform vec3 uZenith;
uniform vec3 uHorizon;
uniform vec3 uSunDir;
uniform float uDaylight;
uniform float uTime;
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
  // two suns: a great red sun and a small fierce blue one that trails it
  float sd = dot(d, uSunDir);
  float sunUp = 0.3 + uDaylight;
  c += vec3(1.0, 0.45, 0.25) * pow(max(sd, 0.0), 28.0) * 0.55 * sunUp;
  if (sd > 0.9955) { float lim = smoothstep(0.9955, 0.9995, sd); c = mix(c, mix(vec3(1.0, 0.32, 0.12), vec3(1.0, 0.72, 0.45), lim), 0.97); }
  vec3 s2 = normalize(rotY(uSunDir, 0.42) + vec3(0.0, 0.1, 0.0));
  float sd2 = dot(d, s2);
  c += vec3(0.4, 0.65, 1.0) * pow(max(sd2, 0.0), 300.0) * 0.45 * sunUp;
  if (sd2 > 0.99955) c = vec3(0.92, 0.97, 1.0);
  fragColor = vec4(c, 1.0);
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
    val BLIT_FS = """
uniform sampler2D uTex;
uniform float uHurt;
uniform float uWater;
uniform float uSoft;
in vec2 vUV;
out vec4 fragColor;
void main(){
  vec3 c = texture(uTex, vUV).rgb;
  // soft style: dusky violet shadows, warm amber light, a little richer color - a storybook dusk rather than daylight plastic
  float l = dot(c, vec3(0.299, 0.587, 0.114));
  vec3 tint = mix(vec3(0.9, 0.88, 1.1), vec3(1.07, 1.0, 0.9), smoothstep(0.15, 0.75, l));
  vec3 g = mix(vec3(l), c * tint, 1.15);
  g = g * 0.94 + vec3(0.03, 0.025, 0.045);
  c = mix(c, g, uSoft);
  vec2 q = vUV - 0.5;
  float vig = 1.0 - dot(q, q) * 0.9;
  c *= vig;
  c = mix(c, vec3(0.6, 0.05, 0.05), uHurt * (0.3 + dot(q, q) * 1.6));
  c = mix(c, c * vec3(0.35, 0.55, 0.9), uWater);
  fragColor = vec4(c, 1.0);
}
"""
}
