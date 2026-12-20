package com.spyderrex.sigilwild.engine

/** GLSL ES 3.00 shaders. Kept simple and cheap for entry-level phones. */
object Shaders {
    const val ES_HEADER = "#version 300 es\nprecision highp float;\nprecision highp int;\nprecision mediump sampler2D;\n"

    private const val LIGHT = """
uniform float uDaylight;
uniform vec3 uSunLight;      // colour of full sky light right now
uniform vec3 uFogCol;
uniform vec2 uFog;           // start, end
uniform vec3 uCam;
uniform vec4 uDyn[4];        // xyz, radius
uniform vec4 uDynCol[4];
uniform int uDynCount;
uniform float uBright;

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
out vec3 vTint;
out float vSnowK;
out vec2 vUV;
out float vShade;
out float vSky;
out float vBlk;
out vec3 vWP;
void main(){
  vec3 p = vec3(aPos.xyz) / 16.0 + uChunk;
  uint tile = aPos.w;
  uint corner = aInfo.x & 3u;
  uint nrm = aInfo.x >> 2u;
  vec2 cuv = corner == 0u ? vec2(0.0, 1.0) : corner == 1u ? vec2(1.0, 1.0) : corner == 2u ? vec2(1.0, 0.0) : vec2(0.0, 0.0);
  // plants sway at the top
  if (nrm == 6u && corner >= 2u) { p.x += sin(uTime * 1.7 + p.x * 0.9 + p.z * 0.7) * 0.06; p.z += cos(uTime * 1.3 + p.x * 0.6) * 0.05; }
  // water surface breathes
  if (tile == 5u && nrm == 2u) p.y += sin(uTime * 1.2 + p.x * 0.8 + p.z * 0.6) * 0.04 - 0.04;
  float tx = float(tile % 16u); float ty = float(tile / 16u);
  vUV = (vec2(tx, ty) + 0.002 + cuv * 0.996) / vec2(16.0, 6.0);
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
out vec4 fragColor;
void main(){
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
layout(location = 2) in vec4 iPos;    // centre, yaw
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
void main(){
  vec4 a = uInvVP * vec4(vP, 1.0, 1.0);
  vec3 d = normalize(a.xyz / a.w);
  float up = clamp(d.y, -1.0, 1.0);
  vec3 c = mix(uHorizon, uZenith, smoothstep(-0.05, 0.6, up));
  float sd = dot(d, uSunDir);
  c += vec3(1.0, 0.85, 0.6) * pow(max(sd, 0.0), 40.0) * 0.6 * (0.3 + uDaylight);
  if (sd > 0.9975) c = mix(c, vec3(1.0, 0.97, 0.85), 0.95);
  float md = dot(d, -uSunDir);
  if (md > 0.9985) c = mix(c, vec3(0.85, 0.88, 0.95), 0.9 * (1.0 - uDaylight));
  // stars
  if (uDaylight < 0.6 && up > 0.0) {
    vec3 q = floor(d * 160.0);
    float s = h(q);
    if (s > 0.9965) c += vec3(0.8, 0.85, 1.0) * (s - 0.9965) * 280.0 * (1.0 - uDaylight / 0.6) * (0.6 + 0.4 * sin(uTime * 3.0 + s * 50.0));
  }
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
in vec2 vUV;
out vec4 fragColor;
void main(){
  vec3 c = texture(uTex, vUV).rgb;
  vec2 q = vUV - 0.5;
  float vig = 1.0 - dot(q, q) * 0.9;
  c *= vig;
  c = mix(c, vec3(0.6, 0.05, 0.05), uHurt * (0.3 + dot(q, q) * 1.6));
  c = mix(c, c * vec3(0.35, 0.55, 0.9), uWater);
  fragColor = vec4(c, 1.0);
}
"""
}
