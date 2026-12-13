package dev.koth.event;

import dev.koth.data.CameraMatrices;
import dev.koth.render.BufferSource;

public class Render3DEvent extends Event {
    public final BufferSource renderer;
    public final CameraMatrices context;

    public Render3DEvent(BufferSource batchRenderer, CameraMatrices renderContext) {
        this.renderer = batchRenderer;
        this.context = renderContext;
    }
}
