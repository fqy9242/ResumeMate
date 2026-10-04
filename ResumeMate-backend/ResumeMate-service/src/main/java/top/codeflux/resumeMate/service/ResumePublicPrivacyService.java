package top.codeflux.resumeMate.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.fasterxml.jackson.databind.node.TextNode;
import org.springframework.stereotype.Service;
import top.codeflux.resumeMate.domain.ResumeModels.CommunityResume;
import top.codeflux.resumeMate.domain.ResumeModels.ResumeDocumentData;

import java.util.regex.Pattern;

@Service
public class ResumePublicPrivacyService {

    private static final Pattern PHONE = Pattern.compile("(?<!\\d)(?:\\+?86[ -]?)?(1[3-9]\\d)[ -]?\\d{4}[ -]?(\\d{4})(?!\\d)");
    private static final Pattern EMAIL = Pattern.compile("([A-Za-z0-9._%+-]{1,3})[A-Za-z0-9._%+-]*(@[A-Za-z0-9.-]+\\.[A-Za-z]{2,})");
    private static final Pattern ID_CARD = Pattern.compile("(?<![0-9Xx])(\\d{6})\\d{8}(\\d{3}[0-9Xx])(?![0-9Xx])");
    private static final Pattern IM_ACCOUNT = Pattern.compile("(?i)(QQ|微信|Wechat|wx)[:：\\s]*([A-Za-z0-9_-]{4,})");
    private static final Pattern NAME_LABEL = Pattern.compile("(姓名\\s*[:：]\\s*)([^\\r\\n，,；;]{1,30})");
    private static final Pattern LEADING_NAME = Pattern.compile("\\A\\s*([\\p{IsHan}]{2,6})(?=\\s*(?:\\r?\\n|$))");
    private static final Pattern SECTION_NAME = Pattern.compile("简历|经历|技能|评价|信息|意向|教育|项目|工作|大学");
    private final ObjectMapper mapper = new ObjectMapper();

    public String maskResumeText(String value, String privateName) {
        String text = value == null ? "" : value;
        String name = privateName;
        if (name == null || name.isBlank()) {
            var match = LEADING_NAME.matcher(text);
            if (match.find() && !SECTION_NAME.matcher(match.group(1)).find()) name = match.group(1);
        }
        return maskText(text, name);
    }

    public String maskText(String value, String privateName) {
        String text = value == null ? "" : value;
        if (privateName != null && !privateName.isBlank()) text = text.replace(privateName, maskName(privateName));
        text = PHONE.matcher(text).replaceAll("$1****$2");
        text = ID_CARD.matcher(text).replaceAll("$1********$2");
        text = IM_ACCOUNT.matcher(text).replaceAll("$1：******");
        text = EMAIL.matcher(text).replaceAll("$1***$2");
        return NAME_LABEL.matcher(text).replaceAll("$1***");
    }

    public String maskName(String value) {
        if (value == null || value.isBlank()) return "匿名用户";
        return value.substring(0, 1) + "*".repeat(Math.max(1, value.length() - 1));
    }

    public <T> T redact(T value, Class<T> type, String privateName) {
        if (value == null) return null;
        return mapper.convertValue(redactNode(mapper.valueToTree(value), privateName, ""), type);
    }

    public CommunityResume redactCommunityResume(CommunityResume resume) {
        String privateName = resume.resume() == null ? "" : resume.resume().name();
        String title = resume.position() == null || resume.position().isBlank() ? "公开简历" : resume.position() + "简历";
        return new CommunityResume(
                resume.id(), maskText(title, privateName), maskText(resume.position(), privateName), resume.templateTitle(),
                "公开简历", "", resume.publicVisible(), resume.sourceType(), resume.contentType(),
                redact(resume.review(), top.codeflux.resumeMate.domain.ResumeModels.ResumeReview.class, privateName),
                resume.createdAt(), resume.updatedAt(), redact(resume.resume(), ResumeDocumentData.class, privateName),
                resume.ownerId(), maskText(resume.ownerName(), privateName), resume.likeCount(), resume.favoriteCount(),
                resume.commentCount(), resume.liked(), resume.favorited(), resume.comments()
        );
    }

    private JsonNode redactNode(JsonNode node, String privateName, String field) {
        if ("photoStorageKey".equals(field)) return TextNode.valueOf("");
        if ("photoUrl".equals(field)) return node;
        if (node.isTextual()) return TextNode.valueOf(maskText(node.asText(), privateName));
        if (node.isObject()) {
            ObjectNode redacted = mapper.createObjectNode();
            node.properties().forEach(entry -> redacted.set(entry.getKey(), redactNode(entry.getValue(), privateName, entry.getKey())));
            return redacted;
        }
        if (node.isArray()) {
            var redacted = mapper.createArrayNode();
            node.forEach(item -> redacted.add(redactNode(item, privateName, field)));
            return redacted;
        }
        return node;
    }
}
