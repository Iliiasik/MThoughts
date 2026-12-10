package mt.client.service;

import mt.common.UserSlide;
import mt.server.UserContentInitializer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.Collections;
import java.util.List;
import java.util.Map;

public class UserContentLoader {
    private static final Logger LOGGER = LoggerFactory.getLogger("MidnightThoughts");

    private Map<String, List<UserSlide>> serverContent = null;

    public void applyServerContent(Map<String, List<UserSlide>> content) {
        this.serverContent = content;
        LOGGER.info("Received {} user content entries from server", content.size());
    }

    public void clearServerContent() {
        this.serverContent = null;
    }

    public List<UserSlide> loadEntries(String language, String category) {
        if (serverContent != null) {
            return serverContent.getOrDefault(language + ":" + category, Collections.emptyList());
        }
        return UserContentInitializer.readEntries(language, category);
    }
}
