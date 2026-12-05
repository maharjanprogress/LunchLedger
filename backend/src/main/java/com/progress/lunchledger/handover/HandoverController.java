package com.progress.lunchledger.handover;

import com.progress.lunchledger.handover.HandoverDtos.HandoverRequest;
import com.progress.lunchledger.handover.HandoverDtos.HandoverResponse;
import com.progress.lunchledger.security.CurrentUser;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/handovers")
@RequiredArgsConstructor
public class HandoverController {

    private final HandoverService service;
    private final CurrentUser me;

    @GetMapping("/{id}")
    public HandoverResponse get(@PathVariable Long id) {
        return service.get(me.id(), id);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public HandoverResponse create(@Valid @RequestBody HandoverRequest req) {
        return service.create(me.id(), req);
    }

    @PutMapping("/{id}")
    public HandoverResponse update(@PathVariable Long id, @Valid @RequestBody HandoverRequest req) {
        return service.update(me.id(), id, req);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable Long id) {
        service.delete(me.id(), id);
    }
}
