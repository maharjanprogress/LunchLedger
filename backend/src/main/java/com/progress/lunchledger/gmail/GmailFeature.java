package com.progress.lunchledger.gmail;

import com.progress.lunchledger.common.ApiException;
import com.progress.lunchledger.config.AppProperties;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;

/** Gmail tracking is offered only when Google sign-in is configured and a token encryption key is set. */
@Component
@RequiredArgsConstructor
public class GmailFeature {

    private final AppProperties props;
    private final TokenCipher cipher;

    public boolean available() {
        AppProperties.Client google = props.oauth() == null ? null : props.oauth().google();
        return google != null && google.isConfigured() && cipher.isConfigured();
    }

    public void require() {
        if (!available()) {
            throw new ApiException(HttpStatus.SERVICE_UNAVAILABLE, "Gmail payment tracking isn't set up on this server");
        }
    }

    public java.math.BigDecimal maxAutoAmount() {
        return props.gmail() == null ? null : props.gmail().maxAutoAmount();
    }
}
