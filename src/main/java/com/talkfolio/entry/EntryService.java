package com.talkfolio.entry;

import com.talkfolio.common.BadRequestException;
import com.talkfolio.common.NotFoundException;
import com.talkfolio.entry.EntryDtos.EntryRequest;
import com.talkfolio.user.User;
import com.talkfolio.user.UserService;
import jakarta.validation.Valid;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.validation.annotation.Validated;

import java.util.List;

/**
 * The business logic. Controllers (and later the MCP server) call these methods,
 * so the rules live in ONE place.
 *
 * @Validated + @Valid: the request is checked HERE, not only in the controller.
 * Claude's MCP tools call this service directly (they never pass through a controller),
 * so this is the one place where every caller gets the same checks.
 */
@Service
@Validated
public class EntryService {

    private final EntryRepository entries;
    private final UserService userService;

    public EntryService(EntryRepository entries, UserService userService) {
        this.entries = entries;
        this.userService = userService;
    }

    @Transactional
    public Entry create(String username, @Valid EntryRequest req) {
        User user = userService.getByUsername(username);
        Entry entry = new Entry(user, req.type());
        apply(entry, req);
        return entries.save(entry);
    }

    @Transactional(readOnly = true)
    public List<Entry> list(String username, EntryType type) {
        Long userId = userService.getByUsername(username).getId();
        return type == null
                ? entries.findByUserIdOrderByEntryDateDescIdDesc(userId)
                : entries.findByUserIdAndTypeOrderByEntryDateDescIdDesc(userId, type);
    }

    /** Only public entries: this is what the portfolio website shows. */
    @Transactional(readOnly = true)
    public List<Entry> listPublic(String username, EntryType type) {
        Long userId = userService.getByUsername(username).getId();
        return type == null
                ? entries.findByUserIdAndIsPublicTrueOrderByEntryDateDescIdDesc(userId)
                : entries.findByUserIdAndTypeAndIsPublicTrueOrderByEntryDateDescIdDesc(userId, type);
    }

    @Transactional(readOnly = true)
    public Entry get(String username, Long id) {
        Long userId = userService.getByUsername(username).getId();
        return entries.findByIdAndUserId(id, userId)
                .orElseThrow(() -> new NotFoundException("Entry " + id + " not found"));
    }

    @Transactional
    public Entry update(String username, Long id, @Valid EntryRequest req) {
        Entry entry = get(username, id);
        entry.setType(req.type());
        apply(entry, req);
        return entry; // no save() needed: changes to a managed entity are saved at commit
    }

    /** Changes only the status of a TASK, e.g. TODO -> DONE. Used by the MCP "complete_task" tool. */
    @Transactional
    public Entry setTaskStatus(String username, Long id, TaskStatus status) {
        Entry entry = get(username, id);
        if (entry.getType() != EntryType.TASK) {
            throw new BadRequestException("Entry " + id + " is a " + entry.getType() + ", only TASK entries have a status");
        }
        entry.setStatus(status);
        return entry;
    }

    @Transactional
    public void delete(String username, Long id) {
        entries.delete(get(username, id));
    }

    /** Copies request fields onto the entity and enforces the task-status rule. */
    private void apply(Entry entry, EntryRequest req) {
        if (req.type() == EntryType.TASK) {
            entry.setStatus(req.status() == null ? TaskStatus.TODO : req.status());
        } else if (req.status() != null) {
            throw new BadRequestException("status is only allowed for TASK entries");
        } else {
            entry.setStatus(null);
        }
        entry.setTitle(req.title().trim());
        entry.setDescription(req.description());
        entry.setLink(req.link());
        entry.setTags(req.tags() == null ? null
                : req.tags().stream().map(t -> t.trim().toLowerCase()).distinct().toList());
        entry.setPublic(Boolean.TRUE.equals(req.isPublic()));
        entry.setEntryDate(req.entryDate());
        entry.setExtra(req.extra());
    }
}
