package name.monwf.customiuizer.mods.utils;

/** Folder column and row calculations shared by grid/paging hooks. */
public final class FolderLayout {
    private FolderLayout() {}

    public static int columns(int stored, int nativeCols) {
        if (stored >= 4 && stored <= 6) return stored;
        return nativeCols > 0 ? nativeCols : 3;
    }

    public static int rows(int count, int columns) {
        if (count <= 0 || columns <= 0) return 0;
        return (count + columns - 1) / columns;
    }

    /** The HyperOS MiuiHome folder grid whose GridView.setNumColumns sink we own. */
    public static boolean isModernFolderGridClass(String className) {
        return "com.miui.home.folder.FolderGridView".equals(className);
    }

    /**
     * Width of one actual folder grid item. MiHome's ShortcutIcon measures against the
     * workspace cell width (or its desired compound-title width), which exceeds the real
     * 6-column slot when the folder is fitted to the screen. Use the GridView column width
     * so the item's TextView ellipsizes inside its own cell for every column count.
     */
    public static int itemWidth(int columnWidth, int parentWidth, int columns,
                                int horizontalSpacing, int paddingLeft, int paddingRight) {
        if (columnWidth > 0) return columnWidth;
        if (columns <= 0) return 0;
        int spacing = Math.max(0, columns - 1) * Math.max(0, horizontalSpacing);
        int available = parentWidth - Math.max(0, paddingLeft) - Math.max(0, paddingRight) - spacing;
        return available > 0 ? Math.max(1, available / columns) : 0;
    }
}
