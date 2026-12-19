package com.talkfolio.entry;

import com.talkfolio.entry.EntryDtos.EntryRequest;
import com.talkfolio.entry.EntryDtos.EntryResponse;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * Owner API: full access to a user's entries (public and private).
 * In Step 2/3 this gets protected with an API key.
 */
@RestController
@RequestMapping("/api/users/{username}/entries")
public class EntryController {

    private final EntryService service;

    public EntryController(EntryService service) {
        this.service = service;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public EntryResponse create(@PathVariable String username, @Valid @RequestBody EntryRequest req) {
        return EntryResponse.from(service.create(username, req));
    }

    @GetMapping
    public List<EntryResponse> list(@PathVariable String username,
                                    @RequestParam(required = false) EntryType type) {
        return service.list(username, type).stream().map(EntryResponse::from).toList();
    }

    @GetMapping("/{id}")
    public EntryResponse get(@PathVariable String username, @PathVariable Long id) {
        return EntryResponse.from(service.get(username, id));
    }

    @PutMapping("/{id}")
    public EntryResponse update(@PathVariable String username, @PathVariable Long id,
                                @Valid @RequestBody EntryRequest req) {
        return EntryResponse.from(service.update(username, id, req));
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable String username, @PathVariable Long id) {
        service.delete(username, id);
    }
}
