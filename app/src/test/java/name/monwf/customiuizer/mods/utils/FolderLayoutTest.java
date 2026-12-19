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

    @Test
    public void sixColumnItemsUseActualColumnWidthInsteadOfWorkspaceCell() {
        int workspaceCellWidth = 240;
        int fittedSixColumnWidth = 228;
        int itemWidth = FolderLayout.itemWidth(fittedSixColumnWidth, 1368, 6, 0, 12, 0);
        assertEquals(fittedSixColumnWidth, itemWidth);
        assertTrue(itemWidth < workspaceCellWidth);
        assertEquals(300, FolderLayout.itemWidth(300, 1200, 4, 0, 0, 0));
        assertEquals(260, FolderLayout.itemWidth(260, 1300, 5, 0, 0, 0));
        assertEquals(workspaceCellWidth, FolderLayout.itemWidth(240, 720, 3, 0, 0, 0));
    }

    @Test
    public void itemWidthFallsBackToEvenlyDividedGridOnlyWhenColumnWidthIsUnknown() {
        assertEquals(211, FolderLayout.itemWidth(0, 1320, 6, 8, 12, 0));
        assertEquals(0, FolderLayout.itemWidth(0, 0, 6, 8, 12, 0));
        assertEquals(0, FolderLayout.itemWidth(0, 1320, 0, 8, 12, 0));
        assertEquals(300, FolderLayout.itemWidth(300, 0, 0, 0, 0, 0));
    }
}
