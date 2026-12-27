package org.rufox.next.core.gecko;

import androidx.annotation.Nullable;
import org.mozilla.geckoview.GeckoSession;

public final class RufoxGeckoHistorySafe {
    private RufoxGeckoHistorySafe() {
    }

    @Nullable
    public static GeckoSession.HistoryDelegate.HistoryItem itemAt(
            @Nullable final GeckoSession.HistoryDelegate.HistoryList list,
            final int index
    ) {
        if (list == null || index < 0 || index >= list.size()) {
            return null;
        }
        try {
            return list.get(index);
        } catch (Throwable ignored) {
            return null;
        }
    }

    @Nullable
    public static String uri(@Nullable final GeckoSession.HistoryDelegate.HistoryItem item) {
        if (item == null) {
            return null;
        }
        try {
            return item.getUri();
        } catch (Throwable ignored) {
            return null;
        }
    }

    @Nullable
    public static String title(@Nullable final GeckoSession.HistoryDelegate.HistoryItem item) {
        if (item == null) {
            return null;
        }
        try {
            return item.getTitle();
        } catch (Throwable ignored) {
            return null;
        }
    }
}
