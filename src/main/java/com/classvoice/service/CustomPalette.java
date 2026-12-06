package com.classvoice.service;

/** One of the 20 custom colour slots. Empty slots have null colours. Getters let templates write cp.main and so on. */
public record CustomPalette(int slot, String name, String main, String accent, String deep, String soft, String tint) {

    public static CustomPalette empty(int slot) {
        return new CustomPalette(slot, null, null, null, null, null, null);
    }

    /** A slot counts as filled when main and accent are both set. */
    public boolean isFilled() {
        return main != null && accent != null;
    }

    public int getSlot() { return slot; }
    public String getName() { return name; }
    public String getMain() { return main; }
    public String getAccent() { return accent; }
    public String getDeep() { return deep; }
    public String getSoft() { return soft; }
    public String getTint() { return tint; }
    public boolean getFilled() { return isFilled(); }
}
