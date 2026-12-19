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
}
