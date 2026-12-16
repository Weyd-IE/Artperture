#version 300 es
layout(location = 0) in vec2 aPosition;
layout(location = 1) in vec2 aTexCoord;

uniform vec4 uTileUvRect; // (uOffset, vOffset, uScale, vScale); full image = (0, 0, 1, 1)
uniform float uFlipY;     // +1.0 for screen default framebuffer, -1.0 for top-down FBO targets

out vec2 vGlobalUv;
out vec2 vLocalUv;

void main() {
    gl_Position = vec4(aPosition.x, aPosition.y * uFlipY, 0.0, 1.0);
    vLocalUv = aTexCoord;
    vGlobalUv = uTileUvRect.xy + aTexCoord * uTileUvRect.zw;
}
