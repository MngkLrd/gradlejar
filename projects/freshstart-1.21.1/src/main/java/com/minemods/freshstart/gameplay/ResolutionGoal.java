package com.minemods.freshstart.gameplay;

import net.minecraft.network.chat.Component;

public enum ResolutionGoal {
    EXPLORER("explorer", 5),
    MINER("miner", 24),
    BUILDER("builder", 64),
    GUARDIAN("guardian", 15);

    private final String id;
    private final int target;

    ResolutionGoal(String id, int target) {
        this.id = id;
        this.target = target;
    }

    public String id() {
        return id;
    }

    public int target() {
        return target;
    }

    public Component displayName() {
        return Component.translatable("resolution.freshstart." + id);
    }

    public static ResolutionGoal byId(String id) {
        for (ResolutionGoal goal : values()) {
            if (goal.id.equals(id)) {
                return goal;
            }
        }
        return null;
    }
}
