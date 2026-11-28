package com.progress.lunchledger.colleague;

import com.progress.lunchledger.colleague.ColleagueDtos.ColleagueLedger;
import com.progress.lunchledger.colleague.ColleagueDtos.ColleagueRequest;
import com.progress.lunchledger.colleague.ColleagueDtos.ColleagueResponse;
import com.progress.lunchledger.colleague.ColleagueDtos.LinkRequest;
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
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/colleagues")
@RequiredArgsConstructor
public class ColleagueController {

    private final ColleagueService service;
    private final CurrentUser me;

    @GetMapping
    public List<ColleagueResponse> list(@RequestParam(defaultValue = "false") boolean includeArchived) {
        return service.list(me.id(), includeArchived);
    }

    /** Colleague details plus their full lunch/payment history. */
    @GetMapping("/{id}")
    public ColleagueLedger get(@PathVariable Long id) {
        return service.get(me.id(), id);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public ColleagueResponse create(@Valid @RequestBody ColleagueRequest req) {
        return service.create(me.id(), req);
    }

    @PutMapping("/{id}")
    public ColleagueResponse update(@PathVariable Long id, @Valid @RequestBody ColleagueRequest req) {
        return service.update(me.id(), id, req);
    }

    @DeleteMapping("/{id}")
    public ColleagueResponse archive(@PathVariable Long id) {
        return service.archive(me.id(), id);
    }

    @PostMapping("/{id}/restore")
    public ColleagueResponse restore(@PathVariable Long id) {
        return service.restore(me.id(), id);
    }

    @PutMapping("/{id}/link")
    public ColleagueResponse link(@PathVariable Long id, @Valid @RequestBody LinkRequest req) {
        return service.link(me.id(), id, req.userId());
    }

    @DeleteMapping("/{id}/link")
    public ColleagueResponse unlink(@PathVariable Long id) {
        return service.unlink(me.id(), id);
    }
}
