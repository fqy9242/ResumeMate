package top.codeflux.resumeMate.service;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class ResumePublicPrivacyServiceTest {
    private final ResumePublicPrivacyService service = new ResumePublicPrivacyService();

    @Test
    void uploadedResumeLeadingNameAndContactsAreMaskedWithoutStructuredData() {
        assertThat(service.maskResumeText("李明\n13843216789 li.ming@example.test\n项目经历：Spring Boot", ""))
                .doesNotContain("李明", "13843216789", "li.ming@example.test")
                .contains("Spring Boot");
    }

    @Test
    void sectionHeadingIsNotTreatedAsAPersonsName() {
        assertThat(service.maskResumeText("项目经历\n开发接口", ""))
                .isEqualTo("项目经历\n开发接口");
    }
}
