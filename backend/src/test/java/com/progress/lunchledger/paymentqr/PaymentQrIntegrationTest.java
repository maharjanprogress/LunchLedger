package com.progress.lunchledger.paymentqr;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.progress.lunchledger.colleague.Colleague;
import com.progress.lunchledger.support.PostgresIntegrationTest;
import com.progress.lunchledger.user.User;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.MockMvc;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.Arrays;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class PaymentQrIntegrationTest extends PostgresIntegrationTest {

    /** A real 1×1 PNG. */
    private static final byte[] PNG = java.util.Base64.getDecoder().decode(
            "iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAYAAAAfFcSJAAAADUlEQVR42mNk+M9QDwADhgGAWjR9awAAAABJRU5ErkJggg==");

    @Autowired
    private MockMvc mvc;
    @Autowired
    private ObjectMapper json;

    private JsonNode upload(User u, String label, byte[] bytes) throws Exception {
        String body = mvc.perform(multipart("/api/payment-qr")
                        .file(new MockMultipartFile("file", "qr.png", "image/png", bytes))
                        .param("label", label).param("details", "Asha Shrestha · 0011223344")
                        .header(HttpHeaders.AUTHORIZATION, bearer(u)))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return json.readTree(body);
    }

    @Test
    void ownerAndPeopleWithATabCanSeeTheImageOthersCannot() throws Exception {
        User owner = user("owner");
        User payer = user("payer");
        User stranger = user("stranger");
        Colleague tab = linkFriend(owner, payer);

        JsonNode qr = upload(owner, "eSewa", PNG);
        long id = qr.get("id").asLong();
        assertThat(qr.get("contentType").asText()).isEqualTo("image/png");

        mvc.perform(get("/api/payment-qr/{id}/image", id).header(HttpHeaders.AUTHORIZATION, bearer(owner)))
                .andExpect(status().isOk())
                .andExpect(content().contentType("image/png"))
                .andExpect(header().string("X-Content-Type-Options", "nosniff"))
                .andExpect(content().bytes(PNG));
        mvc.perform(get("/api/payment-qr/{id}/image", id).header(HttpHeaders.AUTHORIZATION, bearer(payer)))
                .andExpect(status().isOk());
        mvc.perform(get("/api/payment-qr/{id}/image", id).header(HttpHeaders.AUTHORIZATION, bearer(stranger)))
                .andExpect(status().isNotFound());
        mvc.perform(get("/api/payment-qr/{id}/image", id)).andExpect(status().isUnauthorized());

        mvc.perform(get("/api/tabs/{id}", tab.getId()).header(HttpHeaders.AUTHORIZATION, bearer(payer)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.payTo.qrCodes[0].label").value("eSewa"))
                .andExpect(jsonPath("$.payTo.qrCodes[0].details").value("Asha Shrestha · 0011223344"))
                .andExpect(jsonPath("$.payTo.canCheck").value(false));
    }

    @Test
    void onlyRealImagesAreAccepted() throws Exception {
        User owner = user("owner");
        String auth = bearer(owner);

        mvc.perform(multipart("/api/payment-qr")
                        .file(new MockMultipartFile("file", "qr.png", "image/png", "<svg onload=alert(1)>".getBytes(StandardCharsets.UTF_8)))
                        .param("label", "Fake").header(HttpHeaders.AUTHORIZATION, auth))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("That file isn't a PNG, JPEG or WebP image"));

        byte[] big = Arrays.copyOf(PNG, PaymentQrService.MAX_BYTES + 1);
        mvc.perform(multipart("/api/payment-qr").file(new MockMultipartFile("file", "big.png", "image/png", big))
                        .param("label", "Big").header(HttpHeaders.AUTHORIZATION, auth))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Images can be at most 1 MB"));

        mvc.perform(multipart("/api/payment-qr").file(new MockMultipartFile("file", "qr.png", "image/png", PNG))
                        .param("label", " ").header(HttpHeaders.AUTHORIZATION, auth))
                .andExpect(status().isBadRequest());
    }

    @Test
    void atMostFivePerPerson() throws Exception {
        User owner = user("owner");
        for (int i = 0; i < PaymentQrService.MAX_PER_USER; i++) {
            upload(owner, "QR " + i, PNG);
        }
        mvc.perform(multipart("/api/payment-qr").file(new MockMultipartFile("file", "qr.png", "image/png", PNG))
                        .param("label", "One too many").header(HttpHeaders.AUTHORIZATION, bearer(owner)))
                .andExpect(status().isBadRequest());
    }

    @Test
    void editAndDeleteAreOwnerOnlyAndDeleteRemovesTheFile() throws Exception {
        User owner = user("owner");
        User other = user("other");
        long id = upload(owner, "Bank", PNG).get("id").asLong();
        long filesBefore;
        try (var s = Files.list(UPLOADS.resolve("qr"))) {
            filesBefore = s.count();
        }

        mvc.perform(put("/api/payment-qr/{id}", id).header(HttpHeaders.AUTHORIZATION, bearer(other))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"label\":\"Mine now\"}"))
                .andExpect(status().isNotFound());
        mvc.perform(put("/api/payment-qr/{id}", id).header(HttpHeaders.AUTHORIZATION, bearer(owner))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"label\":\"Nabil Bank\",\"details\":\"\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.label").value("Nabil Bank"))
                .andExpect(jsonPath("$.details").doesNotExist());
        mvc.perform(delete("/api/payment-qr/{id}", id).header(HttpHeaders.AUTHORIZATION, bearer(other)))
                .andExpect(status().isNotFound());

        mvc.perform(delete("/api/payment-qr/{id}", id).header(HttpHeaders.AUTHORIZATION, bearer(owner)))
                .andExpect(status().isNoContent());

        mvc.perform(get("/api/payment-qr/{id}/image", id).header(HttpHeaders.AUTHORIZATION, bearer(owner)))
                .andExpect(status().isNotFound());
        try (var s = Files.list(UPLOADS.resolve("qr"))) {
            assertThat(s.count()).isEqualTo(filesBefore - 1);
        }
    }
}
