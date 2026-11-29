package com.ronan.heyboxlite;

import android.view.View;
import android.widget.FrameLayout;
import android.widget.ScrollView;

/** Replaces document contents without replacing the retained navigation/scroll owners. */
final class NativeDetailViewUpdate {
    private NativeDetailViewUpdate() { }

    static DetailPageAssembler.Result reuse(DetailPageAssembler.Result next,
                                            DetailPager pager, ScrollView article,
                                            ScrollView comments, boolean keepCommentPage) {
        replace(article, next.articleScroll);
        // Article-only updates keep the rendered comments, sort selection and scroll position.
        if (!keepCommentPage) replace(comments, next.commentScroll);
        return new DetailPageAssembler.Result(next.body, next.hsrc, next.authCode,
                next.diagnostics, pager, article, comments, (FrameLayout) pager.getParent(),
                next.articleCommentHost, keepCommentPage ? null : next.commentPageHost,
                next.comments, next.pagePadding,
                next.roundHeaderTop, next.contentBlocks, next.videos);
    }

    private static void replace(ScrollView target, ScrollView source) {
        View content = source.getChildAt(0);
        source.removeView(content);
        target.removeAllViews();
        target.addView(content);
    }
}
