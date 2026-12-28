package com.villagecastles.generator.build;

import com.villagecastles.generator.build.Shape.Run;

/** Rectangles measured off a face: along it, and out from it. */
public final class Site {

    private Site() {}

    public static Shape span(Run run, int u0, int u1, int v0, int v1) {
        return Shape.rect(run.x(u0, v0), run.z(u0, v0), run.x(u1, v1), run.z(u1, v1));
    }
}
