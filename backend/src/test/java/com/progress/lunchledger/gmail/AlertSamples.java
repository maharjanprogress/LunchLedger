package com.progress.lunchledger.gmail;

/**
 * Alert bodies in the two layouts seen from Nepali banks. All names, accounts, ids and balances are made up.
 * "Field" alerts list labelled rows (often an HTML table); "sentence" alerts write one line per event.
 */
public final class AlertSamples {

    private AlertSamples() {
    }

    public static String fieldCredit(String reference, String amount) {
        return """
                Bank Smart
                Dear Customer,

                Your transaction has been completed. Please find the detail of your transaction as below:

                Account Name:    ASHA SHRESTHA
                Transaction ID:    S100001
                Transaction Type:    CREDIT
                Transaction Currency:    NPR
                Transaction Reference:    %s
                Transaction Amount:    %s
                Current Balance:    51234.56
                Transaction Date:    2026-12-05 01:25 PM
                Please do not reply to this email, this is auto generated email.

                Warm Regards,
                Example Bank Ltd.
                """.formatted(reference, amount);
    }

    public static String fieldDebit(String reference, String amount) {
        return fieldCredit(reference, amount).replace("Transaction Type:    CREDIT", "Transaction Type:    DEBIT");
    }

    /** The same alert as an HTML table, as banks usually send it. */
    public static String fieldCreditHtml(String reference, String amount) {
        return """
                <html><head><style>td { font-family: Arial; }</style></head><body>
                <p>Dear Customer,</p>
                <p>Your transaction has been completed.</p>
                <table>
                  <tr><td>Account Name:</td><td>ASHA SHRESTHA</td></tr>
                  <tr><td>Transaction Type:</td><td>CREDIT</td></tr>
                  <tr><td>Transaction Currency:</td><td>NPR</td></tr>
                  <tr><td>Transaction Reference:</td><td>%s</td></tr>
                  <tr><td>Transaction Amount:</td><td>%s</td></tr>
                  <tr><td>Current Balance:</td><td>51,234.56</td></tr>
                </table>
                <p>Warm&nbsp;Regards,<br>Example Bank Ltd.</p>
                </body></html>
                """.formatted(reference, amount);
    }

    public static String sentenceCredit(String amount) {
        return """
                Dear Ms. Asha Shrestha,

                Your a/c 001XX9999 has been Credited by NPR %s on 03Dec26 09:15:22.
                The transaction detail is LAW:1234567890123:EXAMPLEBANK.
                Available Balance on 03Dec26 09:16:40 is NPR 13,250.75

                This is system generated email. For further inquiries please write to us.
                Failing receipt by the bank, within 15 days from the date of print of this message of notice of disagreement
                with any of the entries, confirmation of the correctness of the message as rendered will be assumed.
                """.formatted(amount);
    }

    public static String sentenceDebit(String amount) {
        return sentenceCredit(amount).replace("has been Credited by", "has been Debited by");
    }
}
