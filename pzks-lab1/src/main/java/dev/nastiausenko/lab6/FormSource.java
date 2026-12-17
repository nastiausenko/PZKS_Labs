package dev.nastiausenko.lab6;

public enum FormSource {
    LAB2_PARALLEL("Паралельна форма ЛР-2"),
    LAB3_SORTED("Відсортована форма ЛР-3"),
    LAB3_BALANCED("Збалансована форма ЛР-3"),
    LAB3_GENERATED("Згенерована форма ЛР-3"),
    LAB4_BEST("Найкраща форма ЛР-4"),
    LAB4_GENERATED("Згенерована форма ЛР-4"),
    DIRECTED_SEARCH("Направлений пошук ЛР-6");

    private final String label;

    FormSource(String label) {
        this.label = label;
    }

    public String getLabel() {
        return label;
    }
}
