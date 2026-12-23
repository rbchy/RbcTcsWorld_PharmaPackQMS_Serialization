package com.pharmapack.qms.clearance;

/** The line clearance checklist (docs/FORM_DESIGN.md). Every item needs an answer. */
public enum ClearanceCheckItem {
    PREVIOUS_PRODUCT("Previous product removed from the line"),
    PREVIOUS_LABELS("Previous labels and cartons removed"),
    DOCUMENTS("Documents of the previous batch removed"),
    LINE_CLEANED("Line cleaned"),
    EQUIPMENT("Equipment verified"),
    MATERIALS("Materials for this batch available"),
    ARTWORK("Artwork and version verified"),
    AREA("Surrounding area inspected");

    private final String description;

    ClearanceCheckItem(String description) { this.description = description; }

    public String description() { return description; }
}
