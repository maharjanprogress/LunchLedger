package com.progress.lunchledger.lunch;

import com.progress.lunchledger.lunch.LunchDtos.LunchDetail;
import com.progress.lunchledger.lunch.LunchDtos.LunchRequest;
import com.progress.lunchledger.lunch.LunchDtos.LunchSummary;
import com.progress.lunchledger.security.CurrentUser;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;
import java.util.List;

@RestController
@RequestMapping("/api/lunches")
@RequiredArgsConstructor
public class LunchController {

    private final LunchService service;
    private final CurrentUser me;

    @GetMapping
    public List<LunchSummary> list(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
            @RequestParam(required = false) Long restaurantId) {
        return service.list(me.id(), from, to, restaurantId);
    }

    @GetMapping("/{id}")
    public LunchDetail get(@PathVariable Long id) {
        return service.get(me.id(), id);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public LunchDetail create(@Valid @RequestBody LunchRequest req) {
        return service.create(me.id(), req);
    }

    @PutMapping("/{id}")
    public LunchDetail update(@PathVariable Long id, @Valid @RequestBody LunchRequest req) {
        return service.update(me.id(), id, req);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable Long id) {
        service.delete(me.id(), id);
    }
}
