package com.talkfolio.web;

import org.springframework.stereotype.Component;

import java.net.URI;
import java.util.regex.Pattern;

/**
 * Helper the Thymeleaf templates call as ${@safeLinks.isWeb(url)}.
 *
 * Input validation already blocks bad links, but "extra" is free-form JSON and old data
 * could exist, so the page double-checks before putting any URL in an href.
 * (Defence in depth: two independent locks instead of one.)
 */
@Component("safeLinks")
public class SafeLinks {

    private static final Pattern WEB = Pattern.compile("^https?://\\S+$", Pattern.CASE_INSENSITIVE);

    public boolean isWeb(Object url) {
        return url instanceof String s && WEB.matcher(s.strip()).matches();
    }

    /** "https://github.com/x/y" -> "github.com", for the fake browser bar on project cards. */
    public String host(Object url) {
        if (!isWeb(url)) {
            return "";
        }
        try {
            String host = URI.create(((String) url).strip()).getHost();
            return host == null ? "" : host.replaceFirst("^www\\.", "");
        } catch (IllegalArgumentException e) {
            return "";
        }
    }
}
