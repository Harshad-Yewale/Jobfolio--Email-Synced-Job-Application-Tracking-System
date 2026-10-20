package com.harshadcodes.jobfolio.service;

import com.google.api.client.googleapis.javanet.GoogleNetHttpTransport;
import com.google.api.client.http.javanet.NetHttpTransport;
import com.google.api.client.json.gson.GsonFactory;
import com.google.api.services.gmail.Gmail;
import com.google.api.services.gmail.model.Message;
import com.google.api.services.gmail.model.MessagePart;
import com.google.api.services.gmail.model.MessagePartHeader;
import com.google.api.services.gmail.model.Profile;
import com.harshadcodes.jobfolio.dto.response.EmailContent;
import com.harshadcodes.jobfolio.dto.response.GmailMessageDto;
import com.harshadcodes.jobfolio.entity.EmailConnection;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

@Service
@RequiredArgsConstructor
public class GmailApiService {

    private final GmailOAuthService gmailOAuthService;

    private Gmail buildGmailClient(String accessToken) throws Exception {
        NetHttpTransport transport = GoogleNetHttpTransport.newTrustedTransport();

        return new Gmail.Builder(transport, GsonFactory.getDefaultInstance(), request ->
                request.getHeaders().setAuthorization("Bearer " + accessToken))
                .setApplicationName("Jobfolio")
                .build();
    }

    public String getConnectedEmailAddress(String accessToken) throws Exception {
        Gmail gmail = buildGmailClient(accessToken);
        Profile profile = gmail.users().getProfile("me").execute();
        return profile.getEmailAddress();
    }

    public List<GmailMessageDto> fetchRecentMessages(EmailConnection connection, int maxResults, LocalDateTime since) throws Exception {
        String accessToken = gmailOAuthService.getValidAccessToken(connection);
        Gmail gmail = buildGmailClient(accessToken);

        String query;
        if (since != null) {
            long epochSeconds = since.atZone(java.time.ZoneId.systemDefault()).toEpochSecond();
            query = "after:" + epochSeconds;
        } else {
            query = "newer_than:7d"; // first-ever sync for this account - no pointer yet
        }

        List<Message> messageList = gmail.users().messages().list("me")
                .setMaxResults((long) maxResults)
                .setQ(query)
                .execute()
                .getMessages();

        List<GmailMessageDto> results = new ArrayList<>();

        if (messageList == null) {
            return results;
        }

        for (Message m : messageList) {
            Message fullMessage = gmail.users().messages().get("me", m.getId())
                    .setFormat("metadata")
                    .setMetadataHeaders(List.of("Subject", "From", "Date"))
                    .execute();

            results.add(toDto(fullMessage));
        }

        return results;
    }

    public EmailContent fetchFullMessage(EmailConnection connection, String messageId) throws Exception {
        String accessToken = gmailOAuthService.getValidAccessToken(connection);
        Gmail gmail = buildGmailClient(accessToken);

        Message message = gmail.users().messages().get("me", messageId)
                .setFormat("full")
                .execute();

        String subject = "";
        String from = "";
        MessagePart payload = message.getPayload();

        if (payload != null && payload.getHeaders() != null) {
            for (MessagePartHeader header : payload.getHeaders()) {
                if (header.getName().equalsIgnoreCase("Subject")) {
                    subject = header.getValue();
                } else if (header.getName().equalsIgnoreCase("From")) {
                    from = header.getValue();
                }
            }
        }

        String body = extractReadableBody(payload);

        return new EmailContent(messageId, subject, from, body);
    }

    // Walks the MIME part tree looking for text/plain first, falling back to
    // text/html (converted to plain text) if no plain-text part exists
    private String extractReadableBody(MessagePart part) {
        if (part == null) return "";

        String plainText = findPartByMimeType(part, "text/plain");
        if (plainText != null && !plainText.isBlank()) {
            return cleanText(decodeBase64(plainText));
        }

        String html = findPartByMimeType(part, "text/html");
        if (html != null && !html.isBlank()) {
            String decodedHtml = decodeBase64(html);
            return cleanText(org.jsoup.Jsoup.parse(decodedHtml).text());
        }

        return "";
    }

    // Strips invisible/zero-width Unicode characters (common in HTML email
    // templates as layout padding) and collapses excess whitespace, so we
    // don't waste tokens on characters that carry no real information
    private String cleanText(String text) {
        if (text == null) return "";

        String withoutInvisibles = text.replaceAll("[\\p{Cf}\\p{Co}\\u034F\\u200B-\\u200F\\uFEFF]", "");
        return withoutInvisibles.replaceAll("\\s+", " ").trim();
    }

    private String findPartByMimeType(MessagePart part, String mimeType) {
        if (part.getMimeType() != null && part.getMimeType().equalsIgnoreCase(mimeType)
                && part.getBody() != null && part.getBody().getData() != null) {
            return part.getBody().getData();
        }

        if (part.getParts() != null) {
            for (MessagePart child : part.getParts()) {
                String result = findPartByMimeType(child, mimeType);
                if (result != null) return result;
            }
        }

        return null;
    }

    private String decodeBase64(String data) {
        byte[] decoded = java.util.Base64.getUrlDecoder().decode(data);
        return new String(decoded, java.nio.charset.StandardCharsets.UTF_8);
    }

    private GmailMessageDto toDto(Message message) {
        String subject = "";
        String from = "";

        MessagePart payload = message.getPayload();
        if (payload != null && payload.getHeaders() != null) {
            for (MessagePartHeader header : payload.getHeaders()) {
                if (header.getName().equalsIgnoreCase("Subject")) {
                    subject = header.getValue();
                } else if (header.getName().equalsIgnoreCase("From")) {
                    from = header.getValue();
                }
            }
        }

        return new GmailMessageDto(message.getId(), subject, from, message.getSnippet());
    }
}