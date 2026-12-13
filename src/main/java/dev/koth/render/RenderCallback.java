package dev.koth.render;

import dev.koth.data.CameraMatrices;

public interface RenderCallback {
    void onRender(BufferSource buffers, CameraMatrices context);
}
