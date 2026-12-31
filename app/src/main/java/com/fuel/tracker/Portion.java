package com.fuel.tracker;

final class Portion {
    final String label;
    final double factor;
    Portion(String label, double factor) { this.label = label; this.factor = factor; }
    @Override public String toString() { return label; }
}
