package com.strrs.ai;

public enum Ambiguity {
    LOW(1.0),
    MEDIUM(0.6),
    HIGH(0.3);

    private final double factor;

    Ambiguity(double factor) {
        this.factor = factor;
    }

    public double factor() {
        return factor;
    }
}
