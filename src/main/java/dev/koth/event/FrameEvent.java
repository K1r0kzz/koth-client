package dev.koth.event;

import dev.koth.data.CameraMatrices;
import dev.koth.render.BufferSource;

public class FrameEvent extends Event {
    public final BufferSource renderer;
    public final CameraMatrices context;

    public FrameEvent(BufferSource batchRenderer, CameraMatrices renderContext) {
        this.renderer = batchRenderer;
        this.context = renderContext;
    }
}
