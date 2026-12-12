package com.progress.lunchledger.gmail.parse;

/** One header of an email, in the order it appears in the message. */
public record MessageHeader(String name, String value) {
}
