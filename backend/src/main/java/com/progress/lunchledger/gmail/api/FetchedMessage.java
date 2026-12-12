package com.progress.lunchledger.gmail.api;

import com.progress.lunchledger.gmail.parse.MessageHeader;

import java.time.Instant;
import java.util.List;

/**
 * A Gmail message as needed for payment detection.
 *
 * @param receivedAt Gmail's internal date (when Gmail received it), not the sender's Date header
 * @param headers    top-level headers in message order (Authentication-Results relies on the order)
 * @param text       body as plain text: text/plain parts, plus HTML parts converted to text
 */
public record FetchedMessage(String id, Instant receivedAt, List<MessageHeader> headers, String text) {

    public String header(String name) {
        return headers.stream().filter(h -> h.name().equalsIgnoreCase(name)).map(MessageHeader::value).findFirst().orElse(null);
    }
}
