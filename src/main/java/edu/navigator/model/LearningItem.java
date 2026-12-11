package edu.navigator.model;

import edu.navigator.i18n.InvalidInputException;
import edu.navigator.i18n.Language;

public abstract class LearningItem {
    private final String id;
    private String title;
    /** Optional Chinese title; null or blank means "use the English title". */
    private String titleZh;

    protected LearningItem(String id, String title) {
        this.id = requireText(id, "id");
        this.title = requireText(title, "title");
    }

    public String getId() { return id; }
    public String getTitle() { return title; }
    public String getTitleZh() { return titleZh == null ? "" : titleZh; }
    public void rename(String newTitle) { title = requireText(newTitle, "title"); }
    public void setTitleZh(String value) { titleZh = value == null || value.isBlank() ? null : value.trim(); }

    /** Title in the requested language, falling back to the English title. */
    public String titleIn(Language language) { return language == Language.ZH && !getTitleZh().isEmpty() ? titleZh : title; }

    protected static String requireText(String value, String field) {
        if (value == null || value.isBlank()) throw new InvalidInputException("error.field.blank", field);
        return value.trim();
    }
}
