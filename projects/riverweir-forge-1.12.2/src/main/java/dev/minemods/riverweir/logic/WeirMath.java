package dev.minemods.riverweir.logic;

public final class WeirMath {
    private WeirMath() {}

    public static int requiredRolls(int[] depths, int panelWidth, int panelHeight) {
        if (depths == null || depths.length == 0 || panelWidth <= 0 || panelHeight <= 0)
            throw new IllegalArgumentException("Invalid net geometry");
        int rolls = 0;
        for (int column = 0; column < depths.length; column += panelWidth) {
            int deepest = 0;
            for (int col = column; col < Math.min(depths.length, column + panelWidth); col++) {
                if (depths[col] < 1) throw new IllegalArgumentException("Invalid column depth");
                deepest = Math.max(deepest, depths[col]);
            }
            rolls += (deepest + panelHeight - 1) / panelHeight;
        }
        return rolls;
    }

    public static int salvageRolls(int installed, int wearPercent) {
        if (installed <= 0) return 0;
        if (wearPercent <= 0) return installed;
        if (wearPercent >= 80) return 0;
        if (wearPercent < 40) return Math.max(1, (installed * 3) / 4);
        return installed / 2;
    }

    public static int stage(int wear, int endurance) {
        if (endurance <= 0) return 2;
        return wear >= endurance ? 2 : (wear * 100 >= endurance * 55 ? 1 : 0);
    }
}
