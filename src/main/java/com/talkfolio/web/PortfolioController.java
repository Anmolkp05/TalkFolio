package com.talkfolio.web;

import com.talkfolio.entry.EntryDtos.EntryResponse;
import com.talkfolio.entry.EntryService;
import com.talkfolio.entry.EntryType;
import com.talkfolio.user.User;
import com.talkfolio.user.UserService;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;

import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * The public portfolio website (server-side rendered with Thymeleaf).
 *
 * It reads ONLY public entries, through the same EntryService the public API
 * uses, so the "private stays private" rule lives in one place.
 */
@Controller
public class PortfolioController {

    private final UserService users;
    private final EntryService entries;
    private final String owner;

    public PortfolioController(UserService users, EntryService entries,
                               @Value("${talkfolio.owner-username}") String owner) {
        this.users = users;
        this.entries = entries;
        this.owner = owner;
    }

    @GetMapping("/")
    public String home(Model model) {
        User user = users.getByUsername(owner); // unknown owner -> NotFoundException -> 404 page
        Map<EntryType, List<EntryResponse>> byType = entries.listPublic(owner, null).stream()
                .map(EntryResponse::from)
                .collect(Collectors.groupingBy(EntryResponse::type));

        model.addAttribute("user", user);
        model.addAttribute("projects", byType.getOrDefault(EntryType.PROJECT, List.of()));
        model.addAttribute("achievements", byType.getOrDefault(EntryType.ACHIEVEMENT, List.of()));
        model.addAttribute("learnings", byType.getOrDefault(EntryType.LEARNING, List.of()));
        return "portfolio";
    }
}
