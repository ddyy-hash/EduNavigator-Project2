package edu.navigator.model;

import edu.navigator.i18n.Language;

public final class KnowledgePoint extends LearningItem {
    private final String description;
    private String descriptionZh;

    public KnowledgePoint(String id, String title, String description) {
        super(id, title);
        this.description = description == null ? "" : description.trim();
    }

    public String getDescription() { return description; }
    public String getDescriptionZh() { return descriptionZh == null ? "" : descriptionZh; }
    public void setDescriptionZh(String value) { descriptionZh = value == null || value.isBlank() ? null : value.trim(); }

    public String descriptionIn(Language language) { return language == Language.ZH && !getDescriptionZh().isEmpty() ? descriptionZh : description; }
}
