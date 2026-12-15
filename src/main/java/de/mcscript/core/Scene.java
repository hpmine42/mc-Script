package de.mcscript.core;

import java.util.List;
import java.util.Set;

/** Validated, immutable scene. Each step is a parallel group; groups run in order. */
public record Scene(String name, boolean stopOnError, List<List<Action>> steps) {
    public Scene { steps = steps.stream().map(List::copyOf).toList(); }
    public enum Resource { MOVEMENT, CAMERA, MAIN_HAND, OFF_HAND, INVENTORY, OVERLAY }
    public record Action(String type, int ticks, String direction, float yaw, float pitch, Set<Resource> resources) {
        public Action { resources = Set.copyOf(resources); }
    }
}
