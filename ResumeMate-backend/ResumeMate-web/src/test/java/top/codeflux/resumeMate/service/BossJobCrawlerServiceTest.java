package top.codeflux.resumeMate.service;

import org.junit.jupiter.api.Test;
import top.codeflux.resumeMate.domain.ResumeModels.RelatedJob;
import top.codeflux.resumeMate.domain.ResumeModels.RelatedJobResult;

import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class BossJobCrawlerServiceTest {

    @Test
    void parseApiBodyConvertsBossJobListToRelatedJobs() throws Exception {
        BossJobCrawlerService service = new BossJobCrawlerService(false, "100010000");

        List<RelatedJob> jobs = service.parseApiBody("""
                {
                  "zpData": {
                    "jobList": [
                      {
                        "jobName": "Java后端开发工程师",
                        "brandName": "测试科技",
                        "salaryDesc": "15-25K",
                        "cityName": "上海",
                        "areaDistrict": "浦东新区",
                        "jobExperience": "3-5年",
                        "jobDegree": "本科",
                        "jobLabels": ["Spring Boot", "MySQL"],
                        "encryptJobId": "abc123",
                        "lid": "sample-lid",
                        "securityId": "sample-security"
                      }
                    ]
                  }
                }
                """, 10);

        assertThat(jobs).hasSize(1);
        RelatedJob job = jobs.get(0);
        assertThat(job.title()).isEqualTo("Java后端开发工程师");
        assertThat(job.company()).isEqualTo("测试科技");
        assertThat(job.salary()).isEqualTo("15-25K");
        assertThat(job.location()).isEqualTo("上海 · 浦东新区");
        assertThat(job.experience()).isEqualTo("3-5年");
        assertThat(job.education()).isEqualTo("本科");
        assertThat(job.tags()).contains("Spring Boot", "MySQL");
        assertThat(job.url()).contains("/job_detail/abc123.html");
        assertThat(job.url()).contains("lid=sample-lid");
        assertThat(job.url()).contains("securityId=sample-security");
    }

    @Test
    void parseBingResultsConvertsSearchResultsToRelatedJobs() {
        BossJobCrawlerService service = new BossJobCrawlerService(false, "100010000");

        List<RelatedJob> jobs = service.parseBingResults("""
                <ol>
                  <li class="b_algo">
                    <h2><a href="https://www.liepin.com/job/123.shtml">Java后端开发工程师招聘 - 测试科技</a></h2>
                    <p>上海 · 3-5年 · 本科 · 20-35K，负责 Spring Boot、MySQL、Redis 后端系统开发。</p>
                  </li>
                  <li class="b_algo">
                    <h2><a href="https://www.zhipin.com/web/geek/job?query=Java">Java后端开发工程师招聘 - 搜索结果</a></h2>
                    <p>上海 · 本科 · 20-35K，岗位列表页。</p>
                  </li>
                  <li class="b_algo">
                    <h2><a href="https://example.com/course">Java培训课程</a></h2>
                    <p>课程内容。</p>
                  </li>
                </ol>
                """, 10);

        assertThat(jobs).hasSize(1);
        RelatedJob job = jobs.get(0);
        assertThat(job.title()).isEqualTo("Java后端开发工程师招聘");
        assertThat(job.company()).isEqualTo("测试科技");
        assertThat(job.salary()).isEqualTo("20-35K");
        assertThat(job.location()).isEqualTo("上海");
        assertThat(job.tags()).contains("Java", "Spring Boot", "MySQL", "Redis");
        assertThat(job.url()).isEqualTo("https://www.liepin.com/job/123.shtml");
    }

    @Test
    void disabledCrawlerReturnsPlatformSearchEntriesInsteadOfEmptyList() {
        BossJobCrawlerService service = new BossJobCrawlerService(false, "100010000");

        RelatedJobResult result = service.findRelatedJobs("后端开发", 12);

        assertThat(result.source()).isEqualTo("岗位搜索入口");
        assertThat(result.jobs()).hasSizeGreaterThan(3);
        assertThat(result.jobs()).anySatisfy(job -> {
            assertThat(job.title()).contains("Boss直聘");
            assertThat(job.url()).contains("zhipin.com");
            assertThat(job.tags()).contains("搜索入口");
        });
    }

    @Test
    void parseBingResultsAcceptsCompanyCareerDetailLinks() {
        BossJobCrawlerService service = new BossJobCrawlerService(false, "100010000");

        List<RelatedJob> jobs = service.parseBingResults("""
                <ol>
                  <li class="b_algo">
                    <h2><a href="https://jobs.bytedance.com/referral/pc/position/739000123456/detail">后端开发工程师 - 字节跳动招聘</a></h2>
                    <p>北京 · 3-5年 · 本科 · 25-45K，负责高并发服务、MySQL、Redis 和微服务平台建设。</p>
                  </li>
                  <li class="b_algo">
                    <h2><a href="https://careers.tencent.com/jobdesc.html?postId=180001">后台开发工程师 - 腾讯招聘</a></h2>
                    <p>深圳 · 本科 · 岗位职责包括 Java 后台系统开发、性能优化和服务治理。</p>
                  </li>
                </ol>
                """, 10);

        assertThat(jobs).hasSize(2);
        assertThat(jobs).extracting(RelatedJob::url)
                .contains(
                        "https://jobs.bytedance.com/referral/pc/position/739000123456/detail",
                        "https://careers.tencent.com/jobdesc.html?postId=180001"
                );
    }

    @Test
    void parseBingResultsDecodesBingRedirectLinks() {
        BossJobCrawlerService service = new BossJobCrawlerService(false, "100010000");
        String targetUrl = "https://www.liepin.com/job/1940000001.shtml";
        String encoded = "a1" + Base64.getUrlEncoder().withoutPadding()
                .encodeToString(targetUrl.getBytes(StandardCharsets.UTF_8));

        List<RelatedJob> jobs = service.parseBingResults("""
                <ol>
                  <li class="b_algo">
                    <h2><a href="/ck/a?!&&p=abc&u=%s">Java后端开发工程师招聘 - 测试科技</a></h2>
                    <p>上海 · 3-5年 · 本科 · 20-35K，负责 Spring Boot、MySQL、Redis 后端系统开发。</p>
                  </li>
                </ol>
                """.formatted(encoded), 10);

        assertThat(jobs).hasSize(1);
        assertThat(jobs.get(0).url()).isEqualTo(targetUrl);
    }

    @Test
    void parseDuckDuckGoResultsDecodesRedirectUrl() {
        BossJobCrawlerService service = new BossJobCrawlerService(false, "100010000");

        List<RelatedJob> jobs = service.parseDuckDuckGoResults("""
                <div class="result">
                  <a rel="nofollow" class="result__a" href="/l/?uddg=https%3A%2F%2Fjobs.example.com%2Fjobs%2Fjava-backend">Java后端工程师招聘 | 示例公司</a>
                  <a class="result__snippet">杭州 本科 15-25K，负责微服务和 Redis。</a>
                </div>
                """, 10);

        assertThat(jobs).hasSize(1);
        assertThat(jobs.get(0).url()).isEqualTo("https://jobs.example.com/jobs/java-backend");
        assertThat(jobs.get(0).location()).isEqualTo("杭州");
        assertThat(jobs.get(0).salary()).isEqualTo("15-25K");
    }

    @Test
    void parseLandingPageJobsExtractsDetailLinksFromSearchPage() {
        BossJobCrawlerService service = new BossJobCrawlerService(false, "100010000");

        List<RelatedJob> jobs = service.parseLandingPageJobs("""
                <main>
                  <a href="/web/geek/job?query=Java">Java后端开发工程师列表</a>
                  <section class="job-card">
                    <h3>Java后端开发工程师</h3>
                    <p>上海 · 3-5年 · 本科 · 20-35K，负责 Spring Boot、MySQL、Redis。</p>
                    <a href="/job_detail/detail123.html">查看岗位详情</a>
                  </section>
                </main>
                """,
                "https://www.zhipin.com/web/geek/job?query=Java",
                "Java后端开发工程师招聘 - Boss直聘",
                "上海 本科 20-35K 岗位列表页",
                10);

        assertThat(jobs).hasSize(1);
        RelatedJob job = jobs.get(0);
        assertThat(job.title()).contains("Java");
        assertThat(job.salary()).isEqualTo("20-35K");
        assertThat(job.location()).isEqualTo("上海");
        assertThat(job.tags()).contains("Spring Boot", "MySQL", "Redis");
        assertThat(job.url()).isEqualTo("https://www.zhipin.com/job_detail/detail123.html");
    }

    @Test
    void parseJinaResultsExtractsMarkdownJobLinks() {
        BossJobCrawlerService service = new BossJobCrawlerService(false, "100010000");

        List<RelatedJob> jobs = service.parseJinaResults("""
                Title: Java后端开发工程师招聘信息
                URL Source: https://www.example.com/jobs/search?q=java

                Markdown Content:
                ## Java后端开发工程师
                上海 · 3-5年 · 本科 · 20-35K
                负责 Spring Boot、MySQL、Redis 微服务系统开发。
                [立即查看岗位](https://jobs.example.com/jobs/java-backend)
                """, 10);

        assertThat(jobs).hasSize(1);
        RelatedJob job = jobs.get(0);
        assertThat(job.title()).contains("Java");
        assertThat(job.salary()).isEqualTo("20-35K");
        assertThat(job.location()).isEqualTo("上海");
        assertThat(job.tags()).contains("Spring Boot", "MySQL", "Redis");
        assertThat(job.url()).isEqualTo("https://jobs.example.com/jobs/java-backend");
    }

    @Test
    void jinaReaderDuckDuckGoUrlDoesNotNestReaderEndpoint() {
        BossJobCrawlerService service = new BossJobCrawlerService(false, "100010000");

        String url = service.jinaReaderDuckDuckGoUrl("Java后端开发工程师 招聘");

        assertThat(url).startsWith("https://r.jina.ai/http://html.duckduckgo.com/html/?q=");
        assertThat(url).doesNotContain("r.jina.ai/http://r.jina.ai");
        assertThat(url).contains("Java%E5%90%8E%E7%AB%AF");
    }

    @Test
    void parseJinaResultsDecodesDuckDuckGoRedirectLinks() {
        BossJobCrawlerService service = new BossJobCrawlerService(false, "100010000");

        List<RelatedJob> jobs = service.parseJinaResults("""
                Title: "Java后端开发工程师" 招聘 岗位 site:zhipin.com/job_detail at DuckDuckGo
                URL Source: http://html.duckduckgo.com/html/?q=java

                Markdown Content:
                ## [Java后端开发工程师 (Java/Spring Boot)工作内容_测试科技](http://duckduckgo.com/l/?uddg=https%3A%2F%2Fwww.zhipin.com%2Fjob_detail%2F4034ae66ebbd531f03J43tq7GFZU.html&rut=abc)
                BOSS直聘为您提供Java后端开发工程师工作要求的信息，上海 · 本科 · 20-35K，负责 Spring Boot、MySQL。
                """, 10);

        assertThat(jobs).hasSize(1);
        assertThat(jobs.get(0).url()).isEqualTo("https://www.zhipin.com/job_detail/4034ae66ebbd531f03J43tq7GFZU.html");
        assertThat(jobs.get(0).salary()).isEqualTo("20-35K");
        assertThat(jobs.get(0).location()).isEqualTo("上海");
    }
}
