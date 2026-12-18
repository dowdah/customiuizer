package name.monwf.customiuizer.mods.utils;

import static org.junit.Assert.assertEquals;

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
}
