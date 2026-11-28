package com.progress.lunchledger.friend;

import com.progress.lunchledger.friend.FriendDtos.FriendRequests;
import com.progress.lunchledger.friend.FriendDtos.FriendResponse;
import com.progress.lunchledger.friend.FriendDtos.SendRequest;
import com.progress.lunchledger.friend.FriendDtos.UserSearchResult;
import com.progress.lunchledger.security.CurrentUser;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequiredArgsConstructor
public class FriendController {

    private final FriendService service;
    private final CurrentUser me;

    @GetMapping("/api/users/search")
    public List<UserSearchResult> search(@RequestParam("q") String q) {
        return service.search(me.id(), q);
    }

    @GetMapping("/api/friends")
    public List<FriendResponse> friends() {
        return service.friends(me.id());
    }

    @DeleteMapping("/api/friends/{userId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void unfriend(@PathVariable Long userId) {
        service.unfriend(me.id(), userId);
    }

    @GetMapping("/api/friends/requests")
    public FriendRequests requests() {
        return service.requests(me.id());
    }

    @PostMapping("/api/friends/requests")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void send(@Valid @RequestBody SendRequest req) {
        service.send(me.id(), req.userId());
    }

    @PostMapping("/api/friends/requests/{id}/accept")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void accept(@PathVariable Long id) {
        service.accept(me.id(), id);
    }

    @DeleteMapping("/api/friends/requests/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void removeRequest(@PathVariable Long id) {
        service.removeRequest(me.id(), id);
    }
}
