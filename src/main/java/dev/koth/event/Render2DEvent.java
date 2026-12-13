package dev.koth.event;

import dev.koth.data.CameraMatrices;
import dev.koth.render.BufferSource;

public class Render2DEvent extends Event {
    public final BufferSource renderer;
    public final CameraMatrices context;

    public Render2DEvent(BufferSource batchRenderer, CameraMatrices renderContext) {
        this.renderer = batchRenderer;
        this.context = renderContext;
    }
}
