package ai.craft.geminiservice.service;

import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

@Component
public class UrlExtractor {
    private static final Pattern URL_PATTERN = Pattern.compile("(https?://[^\\s]+)");

    public List<String> extract(String text) {
        Matcher matcher = URL_PATTERN.matcher(text);
        List<String> urls = new ArrayList<>();
        while (matcher.find()) {
            String url = matcher.group(1).replaceAll("[),.]+$", "");
            urls.add(url);
        }
        return urls;
    }
}
