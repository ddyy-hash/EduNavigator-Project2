package edu.navigator.ui;

import edu.navigator.auth.Permission;
import java.io.IOException;

/**
 * Command pattern: one numbered menu entry. A null permission means every signed-in user may use it;
 * otherwise the entry is hidden from, and refused to, users whose role lacks the permission.
 */
record MenuItem(String key, String sectionKey, String labelKey, Permission permission, Action action) {
    @FunctionalInterface interface Action { void run() throws IOException; }
}
