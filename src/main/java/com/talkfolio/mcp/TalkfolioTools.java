package com.talkfolio.mcp;

import com.talkfolio.common.BadRequestException;
import com.talkfolio.entry.Entry;
import com.talkfolio.entry.EntryDtos.EntryRequest;
import com.talkfolio.entry.EntryDtos.EntryResponse;
import com.talkfolio.entry.EntryService;
import com.talkfolio.entry.EntryType;
import com.talkfolio.entry.TaskStatus;
import org.springframework.ai.mcp.annotation.McpTool;
import org.springframework.ai.mcp.annotation.McpTool.McpAnnotations;
import org.springframework.ai.mcp.annotation.McpToolParam;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.List;

/**
 * The MCP "tools" Claude can call.
 *
 * How it works: Spring AI scans this class, finds every method marked @McpTool,
 * and publishes it on the /mcp endpoint with a JSON schema built from the
 * method's parameters. When Claude calls a tool, Spring AI turns the JSON
 * arguments into Java values, calls the method, and sends the return value
 * back as JSON.
 *
 * The descriptions matter a lot: they are the only thing Claude reads to
 * decide WHEN to use a tool and WHAT to pass. Write them like instructions.
 *
 * This class has no business rules of its own. It just calls EntryService,
 * the same service the REST controllers use, so Claude and the website
 * always follow the same rules.
 */
@Component
public class TalkfolioTools {

    private final EntryService service;

    /** Single-user for now: every tool works on this user's entries. */
    private final String owner;

    public TalkfolioTools(EntryService service,
                          @Value("${talkfolio.owner-username}") String owner) {
        this.service = service;
        this.owner = owner;
    }

    @McpTool(name = "add_entry",
            description = """
                    Add a new item to the user's TalkFolio log. Use type PROJECT for something they built, \
                    ACHIEVEMENT for an award/certificate/win, LEARNING for something they learned (daily log), \
                    TASK for a todo. Projects, achievements and learnings are usually public (shown on the \
                    portfolio); tasks are usually private.""",
            annotations = @McpAnnotations(title = "Add entry", readOnlyHint = false,
                    destructiveHint = false, idempotentHint = false, openWorldHint = false))
    public EntryResponse addEntry(
            @McpToolParam(description = "PROJECT, ACHIEVEMENT, LEARNING or TASK") EntryType type,
            @McpToolParam(description = "Short title, max 200 characters") String title,
            @McpToolParam(description = "Longer details", required = false) String description,
            @McpToolParam(description = "A URL, e.g. GitHub repo or certificate link", required = false) String link,
            @McpToolParam(description = "Lowercase keywords, e.g. [\"java\", \"dsa\"]", required = false) List<String> tags,
            @McpToolParam(description = "true = show on the public portfolio. Defaults to false", required = false) Boolean isPublic,
            @McpToolParam(description = "Date in YYYY-MM-DD format. Defaults to today", required = false) String entryDate,
            @McpToolParam(description = "Only for TASK: TODO, IN_PROGRESS or DONE. Defaults to TODO", required = false) TaskStatus status) {

        if (type == null || title == null || title.isBlank()) {
            throw new BadRequestException("type and title are required");
        }
        EntryRequest req = new EntryRequest(type, title, description, link, tags, status,
                isPublic, parseDate(entryDate), null);
        return EntryResponse.from(service.create(owner, req));
    }

    @McpTool(name = "list_entries",
            description = """
                    List the user's entries, newest first. Optionally filter by type, and for tasks by status. \
                    Use this to answer questions like "what are my pending tasks?" or "what did I learn this week?", \
                    and to find an entry's id before updating it.""",
            annotations = @McpAnnotations(title = "List entries", readOnlyHint = true,
                    destructiveHint = false, idempotentHint = true, openWorldHint = false))
    public List<EntryResponse> listEntries(
            @McpToolParam(description = "Only this type: PROJECT, ACHIEVEMENT, LEARNING or TASK", required = false) EntryType type,
            @McpToolParam(description = "Only tasks with this status: TODO, IN_PROGRESS or DONE", required = false) TaskStatus status) {

        return service.list(owner, type).stream()
                .filter(e -> status == null || e.getStatus() == status)
                .map(EntryResponse::from)
                .toList();
    }

    @McpTool(name = "get_entry",
            description = "Get one entry by its id, with all its fields.",
            annotations = @McpAnnotations(title = "Get entry", readOnlyHint = true,
                    destructiveHint = false, idempotentHint = true, openWorldHint = false))
    public EntryResponse getEntry(@McpToolParam(description = "The entry id") Long id) {
        return EntryResponse.from(service.get(owner, id));
    }

    @McpTool(name = "update_entry",
            description = """
                    Change an existing entry. Only send the fields you want to change; every field you leave \
                    out keeps its current value. Use list_entries first if you don't know the id.""",
            annotations = @McpAnnotations(title = "Update entry", readOnlyHint = false,
                    destructiveHint = false, idempotentHint = true, openWorldHint = false))
    public EntryResponse updateEntry(
            @McpToolParam(description = "The entry id") Long id,
            @McpToolParam(description = "New title", required = false) String title,
            @McpToolParam(description = "New description", required = false) String description,
            @McpToolParam(description = "New link", required = false) String link,
            @McpToolParam(description = "New tag list (replaces the old tags)", required = false) List<String> tags,
            @McpToolParam(description = "Show on the public portfolio or not", required = false) Boolean isPublic,
            @McpToolParam(description = "New date in YYYY-MM-DD format", required = false) String entryDate,
            @McpToolParam(description = "Only for TASK: TODO, IN_PROGRESS or DONE", required = false) TaskStatus status) {

        // Partial update: start from what is stored, overwrite only what Claude sent.
        Entry current = service.get(owner, id);
        EntryRequest req = new EntryRequest(
                current.getType(),
                title != null ? title : current.getTitle(),
                description != null ? description : current.getDescription(),
                link != null ? link : current.getLink(),
                tags != null ? tags : current.getTags(),
                status != null ? status : current.getStatus(),
                isPublic != null ? isPublic : current.isPublic(),
                entryDate != null ? parseDate(entryDate) : current.getEntryDate(),
                current.getExtra());
        return EntryResponse.from(service.update(owner, id, req));
    }

    @McpTool(name = "complete_task",
            description = "Mark a TASK as DONE. Use list_entries with type TASK first if you don't know the id.",
            annotations = @McpAnnotations(title = "Complete task", readOnlyHint = false,
                    destructiveHint = false, idempotentHint = true, openWorldHint = false))
    public EntryResponse completeTask(@McpToolParam(description = "The task's entry id") Long id) {
        return EntryResponse.from(service.setTaskStatus(owner, id, TaskStatus.DONE));
    }

    @McpTool(name = "delete_entry",
            description = "Permanently delete an entry. Only do this when the user clearly asks to delete it.",
            annotations = @McpAnnotations(title = "Delete entry", readOnlyHint = false,
                    destructiveHint = true, idempotentHint = true, openWorldHint = false))
    public String deleteEntry(@McpToolParam(description = "The entry id") Long id) {
        service.delete(owner, id);
        return "Deleted entry " + id;
    }

    /** Claude sends dates as text, so we parse them here and give a clear error if the format is wrong. */
    private static LocalDate parseDate(String text) {
        if (text == null || text.isBlank()) {
            return null; // the entity turns null into "today"
        }
        try {
            return LocalDate.parse(text.trim());
        } catch (DateTimeParseException ex) {
            throw new BadRequestException("entryDate must look like 2026-12-19, got: " + text);
        }
    }
}
