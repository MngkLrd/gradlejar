package dev.minemods.riverweir.logic;

import dev.minemods.riverweir.RiverWeirMod;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;

public enum WeirTier {
    JUTE(0, "net_roll", 16, 6, 3, 100, 2, 0.26f, 180, 1, 3, 2400),
    BRONZE(1, "bronze_net_roll", 24, 10, 5, 220, 18, 0.40f, 120, 1, 2, 1800),
    IRON(2, "iron_net_roll", 32, 16, 8, 360, 27, 0.55f, 80, 1, 1, 1200);

    public final int id;
    public final String rollId;
    public final int maxSpan, maxDepth, panelHeight, endurance, storage;
    public final int cooldownTicks, catchWear, clogPerCatch, passiveCatchInterval;
    public final float catchChance;

    WeirTier(int id, String rollId, int maxSpan, int maxDepth, int panelHeight, int endurance,
             int storage, float catchChance, int cooldownTicks, int catchWear, int clogPerCatch,
             int passiveCatchInterval) {
        this.id = id;
        this.rollId = rollId;
        this.maxSpan = maxSpan;
        this.maxDepth = maxDepth;
        this.panelHeight = panelHeight;
        this.endurance = endurance;
        this.storage = storage;
        this.catchChance = catchChance;
        this.cooldownTicks = cooldownTicks;
        this.catchWear = catchWear;
        this.clogPerCatch = clogPerCatch;
        this.passiveCatchInterval = passiveCatchInterval;
    }

    public static WeirTier byId(int id) {
        for (WeirTier tier : values()) if (tier.id == id) return tier;
        return JUTE;
    }

    public Item getRollItem() {
        switch (this) {
            case BRONZE: return RiverWeirMod.BRONZE_NET_ROLL;
            case IRON: return RiverWeirMod.IRON_NET_ROLL;
            default: return RiverWeirMod.NET_ROLL;
        }
    }

    public boolean isRoll(ItemStack stack) {
        return stack != null && !stack.isEmpty() && stack.getItem() == getRollItem();
    }
}
