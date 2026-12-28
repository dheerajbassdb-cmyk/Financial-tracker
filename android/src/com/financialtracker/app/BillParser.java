package com.financialtracker.app;

import java.util.Calendar;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * On-device parser for bill / payment notifications. Pure Java so it can be
 * unit-tested on a desktop JVM. Conservative by design:
 *  - OTPs, verification codes and personal-chat apps are always ignored.
 *  - Only finance/bill/payment keywords with a rupee amount qualify.
 *  - A result is only ever a *suggestion* queued for Accept/Dismiss in the
 *    UI; nothing is auto-marked paid or overwritten by this parser.
 */
public final class BillParser {
    private BillParser() {}

    public static final class Detected {
        public String kind;      // "bill_due" or "payment_success"
        public String issuer;    // e.g. "Axis Bank credit card"
        public double amount;    // rupees
        public String dueDate;   // yyyy-MM-dd or "" if not found
        public String sourcePkg;
        public String rawTitle;
        public String rawText;
        public long detectedAt;
        public String dedupeKey() {
            return kind + "|" + issuer.toLowerCase(Locale.ROOT) + "|" + amount + "|" + dueDate;
        }
    }

    private static final String[] CHAT_PKGS = {
        "com.whatsapp", "com.whatsapp.w4b", "org.telegram.messenger",
        "com.facebook.orca", "com.instagram.android", "com.snapchat.android",
        "com.google.android.apps.messaging", "com.samsung.android.messaging"
    };

    private static final Pattern AMOUNT = Pattern.compile(
        "(?:\u20B9|rs\\.?|inr)\\s*([0-9][0-9,]*(?:\\.[0-9]{1,2})?)", Pattern.CASE_INSENSITIVE);

    private static final String[] MONTHS = {
        "jan", "feb", "mar", "apr", "may", "jun",
        "jul", "aug", "sep", "oct", "nov", "dec"
    };

    /** Returns a Detected suggestion, or null if the notification is ignored. */
    public static Detected parse(String pkg, String title, String text, long nowMillis) {
        if (pkg == null) pkg = "";
        String p = pkg.toLowerCase(Locale.ROOT);
        for (String chat : CHAT_PKGS) if (p.equals(chat)) return null;
        if (p.equals("com.financialtracker.app")) return null;

        String all = ((title == null ? "" : title) + " " + (text == null ? "" : text)).trim();
        if (all.isEmpty()) return null;
        String low = all.toLowerCase(Locale.ROOT);

        // Never touch OTPs / verification / login codes.
        if (low.contains("otp") || low.contains("one time password")
                || low.contains("one-time password") || low.contains("verification code")
                || low.contains("do not share") || low.contains("login code")) return null;

        Matcher am = AMOUNT.matcher(all);
        if (!am.find()) return null;
        double amount;
        try { amount = Double.parseDouble(am.group(1).replace(",", "")); }
        catch (NumberFormatException e) { return null; }
        if (amount <= 0) return null;

        boolean payment = containsAny(low,
            "payment successful", "payment success", "paid successfully",
            "payment received", "payment of", "successfully paid",
            "bill payment successful", "transaction successful");
        boolean billDue = containsAny(low,
            "bill due", "due date", "payment due", "amount due", "total due",
            "minimum due", "bill generated", "statement generated",
            "pay by", "due on", "overdue", "emi due", "premium due");

        if (!payment && !billDue) return null;
        // A payment-success notice that also mentions a due date is a payment.
        String kind = payment ? "payment_success" : "bill_due";

        Detected d = new Detected();
        d.kind = kind;
        d.amount = amount;
        d.issuer = issuerFor(p, low);
        d.dueDate = "bill_due".equals(kind) ? extractDate(low, nowMillis) : "";
        d.sourcePkg = pkg;
        d.rawTitle = title == null ? "" : title;
        d.rawText = text == null ? "" : text;
        d.detectedAt = nowMillis;
        return d;
    }

    private static boolean containsAny(String s, String... needles) {
        for (String n : needles) if (s.contains(n)) return true;
        return false;
    }

    private static String issuerFor(String pkg, String low) {
        if (low.contains("bobcard") || low.contains("bank of baroda")) return "BOBCARD Uni credit card";
        if (low.contains("axis")) return "Axis Bank credit card";
        if (low.contains("sbi card") || low.contains("sbi cards") || low.contains("sbicard")) return "SBI Cards";
        if (low.contains("hdfc")) return "HDFC Bank credit card";
        if (low.contains("icici")) return "ICICI Bank credit card";
        if (low.contains("kotak")) return "Kotak credit card";
        if (low.contains("idfc")) return "IDFC FIRST credit card";
        if (low.contains("au small") || low.contains("au bank")) return "AU Bank credit card";
        if (low.contains("yes bank")) return "YES Bank credit card";
        if (low.contains("indusind")) return "IndusInd credit card";
        if (low.contains("amex") || low.contains("american express")) return "American Express card";
        if (low.contains("insurance") || low.contains("premium")) return "Insurance premium";
        if (low.contains("electricity") || low.contains("tangedco") || low.contains("eb bill")) return "Electricity bill";
        if (low.contains("emi") || low.contains("loan")) return "Loan / EMI";
        if (pkg.contains("dreamplug") || low.contains("cred")) return "Credit card bill (via CRED)";
        if (pkg.contains("phonepe") || low.contains("phonepe")) return "Bill (via PhonePe)";
        if (pkg.contains("google") || low.contains("google pay") || low.contains("gpay")) return "Bill (via Google Pay)";
        if (low.contains("credit card")) return "Credit card bill";
        return "Bill";
    }

    /** Extract a due date as yyyy-MM-dd, or "" if none is recognisable. */
    static String extractDate(String low, long nowMillis) {
        Calendar now = Calendar.getInstance();
        now.setTimeInMillis(nowMillis);
        int curYear = now.get(Calendar.YEAR);

        // 02/01/2027 or 02-01-2027 (day first, Indian format)
        Matcher m = Pattern.compile("\\b(\\d{1,2})[/-](\\d{1,2})[/-](\\d{4})\\b").matcher(low);
        if (m.find()) return iso(num(m, 3), num(m, 2), num(m, 1));

        // 2 January 2027 / 2 Jan / 2nd Jan 2027
        m = Pattern.compile("\\b(\\d{1,2})(?:st|nd|rd|th)?\\s+(jan|feb|mar|apr|may|jun|jul|aug|sep|oct|nov|dec)[a-z]*(?:\\s*,?\\s*(\\d{4}))?\\b").matcher(low);
        if (m.find()) {
            int month = monthIndex(m.group(2));
            int year = m.group(3) != null ? Integer.parseInt(m.group(3)) : inferYear(now, month, num(m, 1), curYear);
            return iso(year, month, num(m, 1));
        }

        // January 2, 2027 / Jan 2
        m = Pattern.compile("\\b(jan|feb|mar|apr|may|jun|jul|aug|sep|oct|nov|dec)[a-z]*\\s+(\\d{1,2})(?:st|nd|rd|th)?(?:\\s*,?\\s*(\\d{4}))?\\b").matcher(low);
        if (m.find()) {
            int month = monthIndex(m.group(1));
            int year = m.group(3) != null ? Integer.parseInt(m.group(3)) : inferYear(now, month, num(m, 2), curYear);
            return iso(year, month, num(m, 2));
        }
        return "";
    }

    private static int num(Matcher m, int g) { return Integer.parseInt(m.group(g)); }

    private static int monthIndex(String mon) {
        for (int i = 0; i < MONTHS.length; i++) if (MONTHS[i].equals(mon)) return i + 1;
        return 1;
    }

    /** A due date more than ~6 months in the past is probably next year. */
    private static int inferYear(Calendar now, int month, int day, int curYear) {
        Calendar c = Calendar.getInstance();
        c.set(curYear, month - 1, Math.min(day, 28), 0, 0, 0);
        long diffDays = (now.getTimeInMillis() - c.getTimeInMillis()) / 86400000L;
        return diffDays > 180 ? curYear + 1 : curYear;
    }

    private static String iso(int y, int mo, int d) {
        if (mo < 1 || mo > 12 || d < 1 || d > 31) return "";
        return String.format(Locale.ROOT, "%04d-%02d-%02d", y, mo, d);
    }
}
