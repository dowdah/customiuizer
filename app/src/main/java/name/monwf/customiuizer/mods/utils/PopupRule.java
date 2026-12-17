package name.monwf.customiuizer.mods.utils;

/** Pure compatibility rules for expansion and heads-up swipe/open-in-floating-window. */
public final class PopupRule {
    public static final String NATIVE = "NATIVE";
    public static final String DENY = "DENY";
    public static final String ALLOW = "ALLOW";

    private PopupRule() {}

    public static boolean expand(int mode, boolean listed) {
        return (mode == 2 && !listed) || (mode == 3 && listed);
    }

    /**
     * Whether a row should be held system-expanded: the expansion list selects it, it is not
     * on the keyguard and the user has not overridden the expansion state.
     */
    public static boolean systemExpand(int mode, boolean listed, boolean onKeyguard,
                                       boolean hasUserChangedExpansion) {
        return !onKeyguard && !hasUserChangedExpansion && expand(mode, listed);
    }

    /**
     * Whether a selected heads-up row must release a held system-expanded state before the
     * native expand click runs. Otherwise that click sees the row as already expanded and
     * toggles it back to collapsed instead of user-expanding the heads-up view.
     */
    public static boolean releaseHeldSystemExpansion(int mode, boolean listed,
                                                     boolean systemExpanded, boolean userExpanded) {
        return expand(mode, listed) && systemExpanded && !userExpanded;
    }

    public static String swipe(boolean enabled, boolean blocked, boolean listed) {
        if (!enabled) return NATIVE;
        if (blocked) return DENY;
        return listed ? ALLOW : NATIVE;
    }
}
