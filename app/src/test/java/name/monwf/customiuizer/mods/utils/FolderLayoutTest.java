package name.monwf.customiuizer.mods.utils;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class FolderLayoutTest {
    @Test
    public void partialLastRow() {
        assertEquals(4, FolderLayout.columns(3, 4));
        assertEquals(6, FolderLayout.columns(6, 3));
        assertEquals(3, FolderLayout.rows(13, 6));
        assertEquals(0, FolderLayout.rows(0, 4));
    }

    @Test
    public void columnsAndRowsEdgeCases() {
        assertEquals(5, FolderLayout.columns(5, 4));
        assertEquals(4, FolderLayout.columns(4, 3));
        assertEquals(3, FolderLayout.columns(9, 3));
        assertEquals(4, FolderLayout.columns(2, 4));
        assertEquals(4, FolderLayout.columns(4, 0));
        assertEquals(0, FolderLayout.rows(13, 0));
        assertEquals(0, FolderLayout.rows(-1, 4));
        assertEquals(1, FolderLayout.rows(1, 6));
        assertEquals(2, FolderLayout.rows(12, 6));
    }

    @Test
    public void modernGridSinkKeepsNativeThreeAndComputesPartialRows() {
        assertTrue(FolderLayout.isModernFolderGridClass("com.miui.home.folder.FolderGridView"));
        assertFalse(FolderLayout.isModernFolderGridClass("com.miui.home.launcher.FolderGridView"));
        assertFalse(FolderLayout.isModernFolderGridClass("android.widget.GridView"));
        assertEquals(3, FolderLayout.columns(3, 3));
        assertEquals(4, FolderLayout.columns(4, 3));
        assertEquals(5, FolderLayout.columns(5, 3));
        assertEquals(6, FolderLayout.columns(6, 3));
        assertEquals(4, FolderLayout.rows(13, 4));
        assertEquals(4, FolderLayout.rows(15, 4));
        assertEquals(5, FolderLayout.rows(20, 4));
        assertEquals(3, FolderLayout.rows(15, 6));
    }
}
