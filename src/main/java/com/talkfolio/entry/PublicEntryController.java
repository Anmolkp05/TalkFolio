package com.talkfolio.entry;

import com.talkfolio.entry.EntryDtos.EntryResponse;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * Public, read-only API. Your portfolio website calls this.
 * It never returns private entries (like your todo list).
 */
@RestController
@RequestMapping("/api/public/{username}/entries")
public class PublicEntryController {

    private final EntryService service;

    public PublicEntryController(EntryService service) {
        this.service = service;
    }

    @GetMapping
    public List<EntryResponse> list(@PathVariable String username,
                                    @RequestParam(required = false) EntryType type) {
        return service.listPublic(username, type).stream().map(EntryResponse::from).toList();
    }
}
