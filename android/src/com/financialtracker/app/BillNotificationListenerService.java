package com.financialtracker.app;

import android.app.Notification;
import android.os.Bundle;
import android.service.notification.NotificationListenerService;
import android.service.notification.StatusBarNotification;

/**
 * Reads notifications ONLY after the user enables Financial Tracker in
 * Settings > Notification access. Bill/payment notices are parsed on-device
 * (see BillParser) and queued as suggestions for Accept/Dismiss.
 * OTPs and personal chats are ignored; nothing is sent off the phone.
 */
public class BillNotificationListenerService extends NotificationListenerService {

    @Override
    public void onNotificationPosted(StatusBarNotification sbn) {
        try {
            if (sbn == null || sbn.getNotification() == null) return;
            Notification n = sbn.getNotification();
            Bundle extras = n.extras;
            if (extras == null) return;
            String title = charSeq(extras.getCharSequence(Notification.EXTRA_TITLE));
            String text = charSeq(extras.getCharSequence(Notification.EXTRA_TEXT));
            String big = charSeq(extras.getCharSequence(Notification.EXTRA_BIG_TEXT));
            if (big.length() > text.length()) text = big;
            String sub = charSeq(extras.getCharSequence(Notification.EXTRA_SUB_TEXT));
            String combined = (text + " " + sub).trim();

            BillParser.Detected d = BillParser.parse(
                    sbn.getPackageName(), title, combined, System.currentTimeMillis());
            if (d != null) DetectedStore.add(this, d);
        } catch (Exception ignored) {
            // Never crash on a malformed notification.
        }
    }

    private static String charSeq(CharSequence cs) {
        return cs == null ? "" : cs.toString();
    }
}
