package com.realtek.crossshare;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;

public class ClipboardPayloadApplier {
    private ClipboardPayloadApplier() {}
    private static final String TAG = "ClipboardPayloadApplier";

    public static void apply(Context ctx, String text, String html) {
        LogUtils.d(TAG, "ClipboardPayloadApplier apply with text length: " +
                (text == null ? 0 : text.length()) +
                ", content length: " + (html == null ? 0 : html.length()));

        ClipboardManager clipboard = (ClipboardManager) ctx.getSystemService(Context.CLIPBOARD_SERVICE);

        String cleanHtml = html
                .replaceAll("(?is)<style.*?>.*?</style>", "")
                .replaceAll("font-family:[^;\"']+;?", "")
                .replaceAll("(?is)<font[^>]*>", "")
                .replaceAll("(?is)</font>", "");

        String plainText = android.text.Html.fromHtml(cleanHtml).toString();
        LogUtils.d(TAG, "plainTexth length: " +plainText.getBytes().length);
        try {
            ClipData clip = ClipData.newHtmlText("label", plainText, cleanHtml);
            clipboard.setPrimaryClip(clip);
            LogUtils.d(TAG, "setPrimaryClip ok");
        } catch (Exception e) {
            LogUtils.e(TAG, "html err：" + e.getMessage());
            if (!isEmpty(text)) {
                ClipData clip = ClipData.newPlainText("label", text);
                clipboard.setPrimaryClip(clip);
                LogUtils.d(TAG, "error .only text");
            }
        }
    }

    private static boolean isEmpty(String str) {
        return str == null || str.trim().length() == 0;
    }
}
