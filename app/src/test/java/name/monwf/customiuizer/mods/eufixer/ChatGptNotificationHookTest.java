package name.monwf.customiuizer.mods.eufixer;

import name.monwf.customiuizer.mods.eufixer.ChatGptNotificationHook.PreviewCache;
import name.monwf.customiuizer.mods.eufixer.ChatGptNotificationHook.PreviewEntry;

import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

public class ChatGptNotificationHookTest {

    @Test
    public void shouldRestoreNotificationHandlesPlaceholderAndPreviewFlags() {
        PreviewEntry entry = new PreviewEntry(
                "notif-1",
                "conv-1",
                "每日简报",
                "今天的任务已完成，点击查看总结。",
                1000L
        );

        assertFalse(ChatGptNotificationHook.shouldRestoreNotification(
                true, "请打开 ChatGPT 查看此通知。", entry));
        assertFalse(ChatGptNotificationHook.shouldRestoreNotification(
                false, "请打开 ChatGPT 查看此通知。", null));
        assertFalse(ChatGptNotificationHook.shouldRestoreNotification(
                false, "请打开 ChatGPT 查看此通知。",
                new PreviewEntry("notif-1", "conv-1", "title", "   ", 1000L)));
        assertFalse(ChatGptNotificationHook.shouldRestoreNotification(
                false, "今天的任务已完成，点击查看总结。", entry));

        assertTrue(ChatGptNotificationHook.shouldRestoreNotification(
                false, "请打开 ChatGPT 查看此通知。", entry));
        assertTrue(ChatGptNotificationHook.shouldRestoreNotification(
                false, "Open ChatGPT to view this notification.", entry));
    }

    @Test
    public void shouldUseBigTextStyleDetectsLongAndMultilineBodies() {
        assertFalse(ChatGptNotificationHook.shouldUseBigTextStyle(null));
        assertFalse(ChatGptNotificationHook.shouldUseBigTextStyle(""));
        assertFalse(ChatGptNotificationHook.shouldUseBigTextStyle("任务已完成"));
        assertTrue(ChatGptNotificationHook.shouldUseBigTextStyle("第一行内容\n第二行内容"));
        assertTrue(ChatGptNotificationHook.shouldUseBigTextStyle(
                "这是一段超过四十个字符的完整通知内容，用于在系统通知栏自动展开 BigTextStyle 显示全部文本。"));
    }

    @Test
    public void previewCachePrefersNotificationIdAndFallsBackToConversationId() {
        PreviewCache cache = new PreviewCache(4, 4);
        PreviewEntry first = new PreviewEntry("nid-1", "cid-shared", "标题1", "正文1", 100L);
        PreviewEntry second = new PreviewEntry("nid-2", "cid-shared", "标题2", "正文2", 200L);
        cache.put(first);
        cache.put(second);

        PreviewEntry foundByNid = cache.find("nid-1", "cid-shared");
        assertNotNull(foundByNid);
        assertEquals("正文1", foundByNid.body);

        PreviewEntry fallbackByCid = cache.find(null, "cid-shared");
        assertNotNull(fallbackByCid);
        assertEquals("正文2", fallbackByCid.body);

        PreviewEntry missingNidFallbackByCid = cache.find("unknown-nid", "cid-shared");
        assertNotNull(missingNidFallbackByCid);
        assertEquals("正文2", missingNidFallbackByCid.body);

        assertNull(cache.find("unknown-nid", "unknown-cid"));
    }

    @Test
    public void previewCacheEvictsOldestBeyondCapacityAndRoundTripsSerialization() {
        PreviewCache cache = new PreviewCache(2, 2);
        cache.put(new PreviewEntry("n1", "c1", "t1", "body1", 1L));
        cache.put(new PreviewEntry("n2", "c2", "标题\t含制表符", "第一行\n第二行 中文内容", 2L));
        cache.put(new PreviewEntry("n3", "c3", "t3", "body3", 3L));

        assertEquals(2, cache.size());
        assertNull(cache.find("n1", "c1"));

        String serialized = cache.serialize();
        PreviewCache restored = new PreviewCache(10, 10);
        restored.loadFromSerialized(serialized);

        assertEquals(2, restored.size());
        PreviewEntry entry2 = restored.find("n2", "c2");
        assertNotNull(entry2);
        assertEquals("标题\t含制表符", entry2.title);
        assertEquals("第一行\n第二行 中文内容", entry2.body);
        assertEquals(2L, entry2.timestampMs);

        PreviewEntry entry3 = restored.find("n3", "c3");
        assertNotNull(entry3);
        assertEquals("body3", entry3.body);
    }
}
