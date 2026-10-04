# ResumeMate 检索增强生成模块设计与实现

> 文档用途：本文件严格依据 ResumeMate 当前代码整理，可作为毕业论文中“关键模块设计”“系统实现”“系统测试”和“答辩说明”的素材。写入论文时应结合学校格式调整章节编号，不建议不加修改地整段照搬。

## 1. 模块概述

ResumeMate 的检索增强生成模块面向简历生成、简历评审、岗位 JD 分析和岗位匹配等业务。传统的大语言模型只依据当前请求中的文本进行回答，无法直接访问用户历史简历、已分析岗位以及系统维护的优秀简历示例。若将全部资料直接拼接到提示词中，不仅会增加输入长度和调用成本，也容易混入与当前任务无关的内容。

为解决上述问题，系统采用检索增强生成（Retrieval-Augmented Generation，RAG）技术。在调用大语言模型前，系统先根据当前任务从知识库中检索相关片段，再将检索结果作为补充上下文交给模型。该过程使模型能够参考系统示例和当前用户历史资料，同时避免一次性传入整个知识库。

本系统采用 Spring AI 官方提供的 `QuestionAnswerAdvisor` 实现朴素 RAG（Naive RAG），没有引入复杂的 Agent 编排、查询改写、多路召回和重排序模型。该方案能够体现 Spring AI 在检索增强生成方面的应用，代码结构清晰，适合本科毕业设计的工作量与可解释性要求。

## 2. 设计目标

RAG 模块需要满足以下目标：

1. **检索有效性**：模型调用前能够检索与当前岗位、简历或用户问题相关的知识片段。
2. **业务覆盖性**：检索增强不能只用于帮助中心，还应覆盖简历生成、评审、匹配和优化等核心业务。
3. **用户隔离性**：系统公共资料可被全部用户检索，用户私有简历和岗位资料只能被其本人检索。
4. **事实安全性**：示例简历只能用于参考结构和表达方式，不能被当作当前用户的真实经历。
5. **运行稳定性**：外部向量接口不可用时，演示系统仍应具备基础检索能力，不能因此无法启动。
6. **数据持久性**：知识片段在应用重启后不能丢失，运行时索引应能从数据库恢复。
7. **实现可解释性**：采用 Spring AI 官方接口完成主要流程，减少难以解释的自研框架和过度设计。

## 3. 技术选型

### 3.1 Spring AI Advisor

Spring AI 的 Advisor API 可以在模型调用前后统一处理请求和响应。系统使用 `QuestionAnswerAdvisor` 完成以下工作：

1. 接收当前用户提示词；
2. 使用提示词作为查询条件访问 `VectorStore`；
3. 获取相似度最高的知识片段；
4. 将检索结果填充到 RAG 提示词模板；
5. 将增强后的用户消息发送给聊天模型。

这与 Spring AI 官方文档给出的标准调用方式一致：

```java
chatClient.prompt()
        .system(systemPrompt)
        .user(userPrompt)
        .advisors(questionAnswerAdvisor)
        .call()
        .content();
```

采用 Advisor 后，业务提示词不再手工拼接 `ragContext`。检索、上下文注入和模型调用形成统一调用链，可以避免出现“知识库已经建立，但实际模型请求没有使用检索结果”的问题。

### 3.2 向量存储

系统使用 Spring AI 的 `SimpleVectorStore` 作为运行时向量索引，并使用 MySQL 表 `resume_rag_chunk` 持久化知识片段与向量数据。

两者职责如下：

| 组件 | 职责 | 选择原因 |
| --- | --- | --- |
| MySQL | 持久化知识正文、来源、可见范围、元数据和向量 | 项目已经使用 MySQL，无需增加新的基础设施 |
| SimpleVectorStore | 在应用运行期间执行向量相似度检索和元数据过滤 | Spring AI 官方实现，接入简单，适合课程设计与毕业设计演示 |
| ResilientVectorStore | 包装运行时向量存储，在检索服务异常时返回空上下文并保留告警日志 | 避免向量接口故障连带阻断原本可用的聊天模型 |

`SimpleVectorStore` 属于内存向量存储，官方将其定位为测试和演示用途。本系统的数据规模有限，并且 MySQL 保存了完整知识数据，因此应用启动时可以从 MySQL 重建运行时索引。若未来数据规模显著增大，可将 `VectorStore` 实现替换为 Redis Vector Store、PGVector 或其他向量数据库，业务层的 Advisor 调用方式不需要改变。

### 3.3 向量模型

系统通过 Spring AI 的 `EmbeddingModel` 接口调用兼容 OpenAI 协议的向量接口。考虑到演示环境可能只配置了聊天模型，或者向量接口临时不可用，系统同时提供确定性的本地特征向量作为降级方案。

| 模式 | 使用场景 | 特点 |
| --- | --- | --- |
| 远程向量接口 | 已配置独立的 Embedding 服务 | 语义表达能力更强，适合作为正式运行模式 |
| 本地稳定向量 | 未配置向量接口或首次调用失败 | 不依赖外部服务，保证系统能够演示，检索能力弱于语义向量 |

系统不会在同一份运行时索引中混合两种向量空间。首次向量调用用于确定本轮运行模式：若远程接口首次调用成功，则本轮固定使用远程模式；若首次调用失败且允许降级，则整体切换至本地模式。远程模式已经成功后出现异常时，系统会明确抛出异常，而不是将后续数据悄悄转换成本地向量，从而避免检索结果失真。

## 4. 总体架构设计

### 4.1 模块架构

```mermaid
flowchart LR
    A1[系统简历示例] --> B[ResumeRagService]
    A2[帮助中心资料] --> B
    A3[用户上传或生成的简历] --> B
    A4[用户提交的岗位 JD] --> B
    A5[岗位搜索结果] --> B

    B --> C[文本提取与分块]
    C --> D[EmbeddingModel]
    D --> E[(resume_rag_chunk)]
    D --> F[SimpleVectorStore]

    G[业务请求] --> H[ResumeRagPromptService]
    H --> I[QuestionAnswerAdvisor]
    I --> F
    F --> J[Top-K 相关知识]
    J --> I
    I --> K[ChatClient]
    K --> L[外部大语言模型]
    L --> M[结构化业务结果]
```

### 4.2 分层职责

| 层次 | 主要类或资源 | 职责 |
| --- | --- | --- |
| 数据持久层 | `ResumeRagRepository` | 保存、更新、删除和查询知识片段 |
| 知识服务层 | `ResumeRagService` | 知识导入、文本分块、向量化、索引重建、检索与用户过滤 |
| 向量适配层 | `ResumeRagEmbeddingModel` | 统一远程向量接口和本地降级模式，保证向量空间一致 |
| 提示词增强层 | `ResumeRagPromptService` | 渲染业务提示词并创建官方 `QuestionAnswerAdvisor` |
| AI 业务层 | `ResumeAiService` | 在各类 AI 业务中挂载 Advisor，解析模型结果并处理降级 |
| 提示词资源 | `src/main/resources/prompts/*.txt` | 集中维护系统提示词、用户提示词和 RAG 上下文模板 |
| 配置层 | `application.yml` | 管理开关、Top-K、相似度阈值、向量模型和超时参数 |

## 5. 知识来源设计

### 5.1 知识来源类型

系统当前维护以下知识来源：

| 来源类型 | `source_type` | 可见范围 | 写入时机 | 主要用途 |
| --- | --- | --- | --- | --- |
| 系统简历示例 | `system-example` | `system` | 应用启动时自动初始化 | 参考简历结构、表达方式和量化思路 |
| 帮助中心资料 | `system-help` | `system` | 应用启动时自动初始化 | 回答系统功能相关问题 |
| 知识目录文件 | `import-file` | `system` | 应用启动时扫描指定目录 | 导入 PDF、DOCX、Markdown 和文本资料 |
| 用户简历 | `resume-archive` | `user` | 简历上传、生成或更新后 | 个性化生成、评审、优化和匹配 |
| 用户岗位 JD | `job-description` | `user` | 用户提交 JD 分析时 | 提取岗位要求并辅助后续匹配 |
| 相关岗位结果 | `related-job` | `user` | 用户搜索相关岗位后 | 学习用户关注的岗位方向和技能要求 |

### 5.2 知识生命周期

1. 新资料进入系统后，业务服务调用 `ResumeRagService`。
2. 系统提取文件或业务对象中的文本。
3. `TokenTextSplitter` 将长文本切分为多个 `Document`。
4. 系统限制单次写入片段数量，避免异常大文件占满知识库。
5. 每个知识片段根据用户、范围、来源和标题生成稳定 ID。
6. `EmbeddingModel` 将文本转换为向量。
7. 知识片段通过 Upsert 方式写入 MySQL，并同步加入运行时 `VectorStore`。
8. 原始简历或岗位资料更新时，系统先删除旧来源对应的片段，再建立新片段。
9. 原始简历删除时，数据库知识片段和运行时索引中的对应文档同时删除。

稳定 ID 使用来源信息生成，相同来源重复导入时会更新已有记录，而不是持续产生重复数据。

## 6. 数据库设计

RAG 知识数据保存在 `resume_rag_chunk` 表中。

| 字段 | 类型 | 说明 |
| --- | --- | --- |
| `id` | `VARCHAR(64)` | 知识分块主键，使用稳定 ID |
| `user_id` | `VARCHAR(64)` | 所属用户 ID；系统资料使用 `system` |
| `scope` | `VARCHAR(30)` | 可见范围，取值为 `system` 或 `user` |
| `source_type` | `VARCHAR(40)` | 来源类型，例如简历、JD 或系统资料 |
| `source_key` | `VARCHAR(160)` | 关联原始业务对象的唯一键 |
| `title` | `VARCHAR(180)` | 知识分块标题 |
| `content` | `MEDIUMTEXT` | 知识分块正文 |
| `embedding_json` | `JSON` | 向量数组，用于启动恢复和数据检查 |
| `metadata_json` | `JSON` | 文件名、岗位、链接等扩展信息 |
| `created_at` | `TIMESTAMP` | 创建时间 |
| `updated_at` | `TIMESTAMP` | 更新时间 |

表中设置两个辅助索引：

1. `idx_resume_rag_visible(scope, user_id)`：用于按可见范围和用户筛选知识；
2. `idx_resume_rag_source(user_id, source_type, source_key)`：用于按业务来源更新或删除知识。

数据库只负责持久化，不直接执行向量相似度计算。应用启动时，`ResumeRagService` 读取数据库中的知识片段，将其恢复为 Spring AI `Document` 并加入 `SimpleVectorStore`。

## 7. 知识入库实现

### 7.1 文本提取

知识目录和用户上传文件支持以下格式：

- PDF；
- DOCX；
- Markdown；
- TXT。

`ResumeTextExtractionService` 根据文件类型提取文本。提取后的文本会进行空白清理和最大长度限制，避免把二进制数据、异常超长文本或空内容写入知识库。

### 7.2 文本分块

系统优先使用 Spring AI 的 `TokenTextSplitter` 对长文本进行分块。分块失败时使用固定长度切分作为兜底。这样既使用了框架提供的标准文本转换组件，也能避免个别异常字符导致整个导入任务失败。

每个业务来源最多写入有限数量的片段。简历和岗位资料通常篇幅较短，该限制能够覆盖主要内容，同时控制运行时索引规模。

### 7.3 向量生成与保存

向量生成过程如下：

```java
List<Double> embedding = embeddingModel.embedAsList(text);
ResumeKnowledgeChunk chunk = new ResumeKnowledgeChunk(
        id, userId, scope, sourceType, sourceKey,
        title, text, embedding, metadataJson
);
resumeRagRepository.upsert(chunk);
vectorStore.add(List.of(toDocument(chunk)));
```

系统通过 `EmbeddingModel` 抽象调用向量模型，因此更换向量服务时不需要修改知识服务和业务服务。

## 8. 检索与生成实现

### 8.1 检索请求

系统通过 `SearchRequest` 统一设置检索参数：

```java
SearchRequest.builder()
        .topK(topK)
        .similarityThreshold(similarityThreshold)
        .filterExpression(visibilityFilter())
        .build();
```

其中：

- `topK` 表示最多返回多少个相关片段，默认值为 4；
- `similarityThreshold` 表示最低相似度阈值，默认值为 0.10；
- `filterExpression` 用于限制当前用户可访问的知识范围。

Top-K 被限制在 1 至 8 之间。较小的 Top-K 可以降低提示词长度，减少不相关资料对模型输出的干扰。

### 8.2 用户隔离

未登录或无法取得用户身份时，检索条件为：

```text
scope == 'system'
```

用户登录后，检索条件为：

```text
scope == 'system' || userId == '<当前用户ID>'
```

因此，用户可以检索系统公共资料和自己的私有资料，但不能检索其他用户的私有简历、岗位 JD 或岗位搜索结果。过滤在向量检索阶段完成，不是在模型返回后再删除内容，从而降低私有数据进入提示词的风险。

### 8.3 Advisor 构建

`ResumeRagPromptService` 负责渲染业务提示词并构建 Advisor：

```java
Advisor advisor = QuestionAnswerAdvisor.builder(resumeRagService.vectorStore())
        .searchRequest(resumeRagService.advisorSearchRequest(contextLimit))
        .promptTemplate(advisorPromptTemplate)
        .build();
```

返回对象中同时包含业务提示词和 Advisor：

```java
public record RenderedRagPrompt(
        String content,
        Advisor advisor,
        boolean augmented
) {
}
```

`ResumeAiService` 在真正调用模型时挂载该 Advisor：

```java
var request = chatClient.prompt()
        .system(systemPrompt)
        .user(userPrompt.content());

if (userPrompt.advisor() != null) {
    request = request.advisors(userPrompt.advisor());
}

String result = request.call().content();
```

以上调用链说明知识检索不是独立执行后丢弃，而是实际参与了最终模型请求。

### 8.4 RAG 上下文模板

RAG 上下文模板独立保存在 `prompts/rag-advisor-user.txt`，核心内容包括：

```text
{query}

以下内容由系统从知识库检索，仅用于辅助理解岗位要求、简历结构和表达方式：
---------------------
{question_answer_context}
---------------------

必须以用户提供的事实为准。参考资料中的经历、技能、数字和成果不属于用户，禁止写成用户事实。
```

`{query}` 和 `{question_answer_context}` 是 `QuestionAnswerAdvisor` 使用的占位符。业务提示词中不再出现手工维护的 `{{ragContext}}`，从而将检索增强逻辑集中在一个位置。

## 9. 提示词管理

提示词没有硬编码在业务方法中，而是统一存放在：

```text
ResumeMate-service/src/main/resources/prompts/
```

每类 AI 功能通常包含一个系统提示词和一个用户提示词。`PromptTemplateService` 负责加载模板并替换变量，`ResumeRagPromptService` 在业务提示词外增加检索主题和 Advisor。

该设计具有以下优点：

1. 修改提示词时不需要修改 Java 业务代码；
2. 各业务提示词相互独立，便于测试和版本管理；
3. RAG 约束集中在统一模板中，避免不同功能出现不同的数据安全规则；
4. 可以通过测试检查业务提示词中是否残留旧的 `ragContext` 占位符。

## 10. RAG 业务覆盖范围

当前以下 AI 功能均通过 `ResumeRagPromptService` 创建并挂载 `QuestionAnswerAdvisor`：

| 业务功能 | 检索重点 | RAG 的作用 |
| --- | --- | --- |
| 帮助中心 AI 助手 | 系统帮助资料 | 根据系统实际功能回答用户问题 |
| 岗位 JD 分析 | 相似岗位和历史 JD | 补充岗位常见隐性要求与技术栈关系 |
| 岗位匹配分析 | 当前岗位、用户简历和历史岗位 | 辅助判断技能、项目和关键词匹配情况 |
| 简历优化建议 | 目标岗位和简历示例 | 参考表达结构并提出针对性建议 |
| 专业技能提取 | 目标岗位和用户已有技能 | 对技能进行分类和岗位化表达 |
| 项目经历优化 | 相似项目表达和岗位要求 | 优化职责、技术方案和项目亮点表达 |
| 岗位关键词推荐 | 简历内容和岗位历史 | 生成多个可用于岗位搜索的关键词 |
| 简历生成引导 | 用户历史简历和岗位要求 | 判断资料缺口并生成追问问题 |
| 简历内容生成 | 用户资料、回答和岗位要求 | 生成更符合目标岗位的简历内容 |
| 简历 AI 评审 | 目标岗位和评审参考 | 输出评分、优势、问题和修改建议 |
| 个人资料诊断 | 用户资料和目标岗位 | 识别资料完整性及求职方向差距 |
| 个人简介生成 | 教育、项目、技能和岗位资料 | 生成基于真实资料的个人简介 |

JSON 修复请求不再次挂载 RAG Advisor。修复请求只负责把模型已经返回的非标准 JSON 转换为合法 JSON，重复检索既没有业务价值，也会增加请求长度。

## 11. 可靠性设计

### 11.1 启动恢复

应用启动时执行以下步骤：

1. 初始化系统简历示例和帮助资料；
2. 扫描配置的知识文件目录；
3. 为历史上缺少向量的数据补全向量；
4. 从 MySQL 读取知识片段；
5. 重建 `SimpleVectorStore` 运行时索引。

因此，应用重启只会丢失内存索引，不会丢失知识数据。索引能够根据数据库内容自动恢复。本地向量模式会复用维度一致的持久化向量；远程向量模式会重新计算向量，避免更换模型后误用旧向量空间。

补全向量和重建索引是两个独立的启动步骤。任一步骤因外部向量服务异常而失败时，系统会记录具体步骤和原因，但不会阻止 Web 应用启动。之后的普通 AI 请求仍可执行，只是本次请求不使用检索上下文。

### 11.2 向量接口降级

系统默认允许本地向量兜底。外部向量接口在首次调用时不可用，系统记录警告日志并统一切换到本地模式。该机制主要用于保证毕业设计演示稳定，不应在论文中描述为与专业语义向量模型完全等价。

若正式部署时已配置可靠的向量服务，可以关闭本地降级：

```text
RESUMEMATE_RAG_LOCAL_EMBEDDING_FALLBACK_ENABLED=false
```

### 11.3 大模型调用降级

RAG 负责提供上下文，但最终生成仍依赖聊天模型。向量检索发生超时或异常时，`ResilientVectorStore` 返回空结果，`QuestionAnswerAdvisor` 继续调用聊天模型，使基础 AI 能力不被向量服务连带阻断。聊天模型本身异常时，现有业务会根据功能返回本地规则结果或明确错误，不会伪造成功结果。知识入库异常也会记录来源和原因，避免单个文件阻止应用启动。

### 11.4 日志设计

系统保留以下关键日志：

- 当前使用远程向量接口还是本地降级模式；
- 向量索引恢复的文档数量和维度；
- 每次检索的返回数量、Top-K、向量维度和是否按用户过滤；
- 每次 AI 请求是否挂载 RAG Advisor；
- AI 请求耗时和结构化输出状态。

框架内部为每个知识片段输出的重复 INFO 日志已调整为 WARN，避免关键调用链被大量无意义日志淹没。

## 12. 安全与隐私设计

### 12.1 私有知识隔离

系统以 `user_id` 和 `scope` 双字段标识知识归属，并将过滤表达式直接传给 `VectorStore`。测试用例分别写入两个用户的岗位资料，再以其中一个用户身份检索，结果只包含该用户资料，不包含另一用户资料。

### 12.2 防止虚构经历

系统级优秀简历示例可能包含其他人的项目、技能和成果。如果模型直接复用这些内容，会产生虚假简历。因此，RAG 模板明确要求：

- 检索资料只用于结构、表达和岗位理解；
- 用户经历、技能、数字和结果必须来自用户资料；
- 资料不足时保守处理或继续向用户提问；
- 不得将参考资料中的事实写成当前用户事实。

该约束同时出现在 RAG 统一模板和部分关键系统提示词中，形成双重限制。

### 12.3 查询长度限制

检索主题和知识正文均设置最大长度，单次返回片段数也受到限制。这可以降低异常大文本带来的内存占用和提示词注入范围。

### 12.4 检索内容防注入

用户上传文件和岗位网页属于不可信数据，可能包含与业务无关的指令文本。统一 Advisor 模板明确要求模型把检索结果只视为参考资料，忽略其中试图改变当前任务、覆盖既有规则、泄露系统提示或要求执行额外操作的内容。该约束不能从理论上完全消除提示注入，但能够建立清晰的数据与指令边界。

## 13. 配置说明

RAG 相关配置位于 `application.yml`，全部支持环境变量覆盖。

| 配置项 | 默认值 | 说明 |
| --- | --- | --- |
| `RESUMEMATE_RAG_ENABLED` | `true` | 是否启用 RAG |
| `RESUMEMATE_RAG_AUTO_SEED` | `true` | 是否初始化系统内置知识 |
| `RESUMEMATE_RAG_AUTO_IMPORT` | `true` | 是否扫描知识文件目录 |
| `RESUMEMATE_RAG_IMPORT_PATH` | `rag-knowledge` | 外部知识文件目录 |
| `RESUMEMATE_RAG_MAX_IMPORT_FILES` | `80` | 单次最多导入文件数 |
| `RESUMEMATE_RAG_TOP_K` | `4` | 默认召回片段数 |
| `RESUMEMATE_RAG_MAX_INDEX_CHUNKS` | `8000` | 运行时索引最多加载的知识片段数，达到上限时优先加载最近更新的数据 |
| `RESUMEMATE_RAG_SIMILARITY_THRESHOLD` | `0.10` | 相似度阈值 |
| `RESUMEMATE_RAG_REMOTE_EMBEDDING_ENABLED` | `false` | 是否调用远程向量接口 |
| `RESUMEMATE_RAG_REMOTE_EMBEDDING_DIMENSIONS` | `1536` | 远程向量预期维度 |
| `RESUMEMATE_RAG_LOCAL_EMBEDDING_FALLBACK_ENABLED` | `true` | 是否允许本地降级 |
| `RESUMEMATE_RAG_LOCAL_EMBEDDING_DIMENSIONS` | `384` | 本地向量维度 |

若使用兼容 OpenAI 协议的独立 Embedding 服务，可配置：

```powershell
$env:RESUMEMATE_RAG_REMOTE_EMBEDDING_ENABLED = "true"
$env:OPENAI_EMBEDDING_BASE_URL = "https://your-embedding-provider.example.com"
$env:OPENAI_EMBEDDING_API_KEY = "your-api-key"
$env:OPENAI_EMBEDDING_MODEL = "text-embedding-3-small"
$env:RESUMEMATE_RAG_REMOTE_EMBEDDING_DIMENSIONS = "1536"
```

聊天模型地址和向量模型地址可以分别配置。不能默认认为任意兼容聊天接口的服务商都提供 Embedding 接口，应以实际服务商文档为准。

## 14. 测试设计与结果

### 14.1 RAG 专项测试

| 测试内容 | 预期结果 |
| --- | --- |
| 无远程向量模型时写入 JD | 仍能生成非空向量并加入索引 |
| 两个用户分别写入私有知识 | 当前用户检索不到另一用户资料 |
| 构建业务提示词 | 返回官方 `QuestionAnswerAdvisor` |
| 执行完整 Advisor 调用链 | 最终发送给聊天模型的 Prompt 包含检索知识和事实约束 |
| 检查业务提示词模板 | 不存在旧的 `{{ragContext}}` 手工占位符 |
| 检查 RAG Advisor 模板 | 包含 `{query}` 和 `{question_answer_context}` |
| 检查外部知识防注入约束 | Advisor 模板明确将检索内容视为不可信数据并忽略其中指令 |
| 远程向量首次调用失败 | 整体切换到固定维度的本地向量空间 |
| 远程模式成功后再次失败 | 明确抛出异常，不混入本地向量 |
| 向量检索过程抛出异常 | 返回空检索结果，聊天模型仍能正常回答 |
| 启动重建索引时远程接口中断 | 记录错误并继续完成应用启动 |
| 运行时索引达到加载上限 | 优先读取最近更新的知识片段 |

### 14.2 回归测试结果

当前 Maven Reactor 完整测试结果为：

```text
Tests run: 48, Failures: 0, Errors: 0, Skipped: 0
BUILD SUCCESS
```

测试覆盖应用上下文启动、数据库连接、认证接口、主要业务接口、岗位检索、数据看板、RAG 提示词、用户知识隔离、向量模式一致性和异步评审等内容。

## 15. 性能与复杂度分析

设运行时索引中包含 `N` 个知识片段，每个向量维度为 `D`。`SimpleVectorStore` 在内存中执行相似度计算，其单次全量检索复杂度近似为 `O(N × D)`。本系统通过以下方式控制规模：

1. 限制导入文件数量；
2. 限制每个来源的知识片段数量；
3. 限制运行时索引最大加载数量；
4. 将 Top-K 限制在较小范围；
5. 使用 MySQL 保存数据，内存索引只承担运行期检索。

对于毕业设计中的中小规模数据，上述方案实现简单且性能足够。若知识片段增长至数十万级，应迁移到具备近似最近邻索引的专用向量数据库，而不应继续扩大 `SimpleVectorStore` 的内存容量。

## 16. 方案特点与创新点表述

论文中建议将创新点表述为“面向求职场景的工程组合创新”，不要夸大为新的 RAG 算法。可从以下角度描述：

1. **多源求职知识闭环**：系统把简历、岗位 JD、岗位搜索结果和系统示例统一转换为知识片段，后续生成结果能够利用用户历史数据。
2. **核心业务全流程增强**：RAG 不只用于问答，还覆盖生成前引导、简历生成、评审、匹配、优化和岗位推荐等过程。
3. **用户级知识隔离**：通过向量检索元数据过滤实现系统知识共享与用户私有知识隔离。
4. **事实约束机制**：统一提示词要求模型只参考表达方式，禁止把示例经历写成用户经历。
5. **可演示的容错设计**：远程向量接口不可用时提供统一降级，同时保证同一索引不混合不同向量空间；检索异常时只跳过增强上下文，不阻断基础模型调用。

## 17. 方案局限性

论文应主动说明以下局限，这比声称系统已经解决所有问题更可信：

1. `SimpleVectorStore` 适合中小规模演示，不适合大规模生产环境；
2. 本地降级向量主要保证系统可用性，语义检索效果弱于专业 Embedding 模型；
3. 当前采用单路向量召回，没有实现关键词与向量混合检索；
4. 当前没有使用独立重排序模型，Top-K 结果直接交给大模型；
5. 知识质量仍依赖导入资料质量，低质量资料可能影响生成结果；
6. 提示词约束只能降低虚构概率，不能从理论上完全消除大模型幻觉。

这些限制不影响毕业设计目标。系统已经形成完整的“知识采集、文本分块、向量化、持久化、检索、上下文增强、模型生成和结果验证”闭环。

## 18. 可直接改写进论文的设计说明

### 18.1 关键模块设计表述

系统设计了基于 Spring AI Advisor 的检索增强生成模块。该模块将系统简历示例、帮助资料、用户历史简历、岗位 JD 和岗位搜索结果统一转换为知识片段，并为知识片段记录来源、用户归属和可见范围。知识正文及向量数据持久化至 MySQL，应用启动时将其恢复到 Spring AI `SimpleVectorStore`，形成运行时向量索引。当用户发起简历生成、评审、岗位匹配或优化请求时，系统根据当前任务构造检索查询，使用 `QuestionAnswerAdvisor` 从向量索引中取得 Top-K 相关片段，并将检索结果作为补充上下文传入大语言模型。该设计避免了将完整知识库直接写入提示词，同时通过元数据过滤保证用户只能访问系统公共知识和本人私有知识。

### 18.2 系统实现表述

RAG 功能主要由 `ResumeRagService`、`ResumeRagEmbeddingModel`、`ResilientVectorStore`、`ResumeRagPromptService` 和 `ResumeAiService` 协作完成。`ResumeRagService` 负责文本提取、知识分块、向量生成、数据库写入和运行时索引维护；`ResumeRagEmbeddingModel` 基于 Spring AI `EmbeddingModel` 接口适配远程向量服务，并在首次调用失败时提供本地降级；`ResilientVectorStore` 隔离检索故障，保证空检索结果不会阻断聊天模型；`ResumeRagPromptService` 加载外部提示词模板并创建 `QuestionAnswerAdvisor`；`ResumeAiService` 在实际 `ChatClient` 请求中挂载 Advisor，使检索结果参与最终模型调用。系统通过 `SearchRequest` 设置 Top-K、相似度阈值和用户可见范围过滤表达式，并在统一 RAG 模板中限制模型不得将参考资料中的经历和成果作为用户事实。

### 18.3 测试表述

为验证 RAG 模块的正确性，系统分别对知识向量生成、Advisor 构建、提示词模板、用户数据隔离、向量模式一致性和故障恢复进行测试。测试首先验证在未配置远程向量接口时系统仍可建立可检索索引；随后为两个测试用户写入不同岗位资料，并确认用户只能检索本人资料；同时检查所有 RAG 业务提示词已移除手工上下文占位符，统一使用 Spring AI `QuestionAnswerAdvisor`。调用链测试还将知识写入真实 `SimpleVectorStore`，执行 Advisor 后检查聊天模型实际收到的 Prompt，确认其中包含检索资料和事实约束。此外，测试验证远程向量接口首次失败时系统能够整体降级、远程模式确定后不会混入本地向量、启动重建失败不会阻止应用启动、检索失败时聊天模型仍能正常回答，以及索引达到上限时会优先读取最近更新资料。完整回归测试共执行 48 个测试用例，均未出现失败或异常。

## 19. 答辩常见问题

### 19.1 为什么不用复杂的 Modular RAG？

本系统数据规模和检索任务相对明确，主要目标是为简历生成与评审提供相关参考。Spring AI 官方将 `QuestionAnswerAdvisor` 定义为朴素 RAG 实现，已经包含检索和上下文增强的完整流程。引入查询改写、多个检索器和重排序模型会增加部署成本和故障点，但对当前规模的收益有限，因此选择结构更清晰的方案。

### 19.2 为什么 MySQL 和 VectorStore 都要保存数据？

MySQL 负责可靠持久化，`SimpleVectorStore` 负责运行时相似度检索。应用重启后可以从 MySQL 恢复索引。两者并非重复数据库，而是分别承担持久化和检索职责。

### 19.3 如何证明 RAG 真正参与了模型调用？

业务层生成的是包含 `Advisor` 的 `RenderedRagPrompt`，`ResumeAiService` 在最终 `ChatClient` 请求中调用 `.advisors(advisor)`。日志会记录 `ragAdvisor=QuestionAnswerAdvisor`，测试也验证了业务提示词能够创建官方 Advisor，因此不是只查询知识库后未使用结果。

### 19.4 如何防止其他用户的简历被检索？

每个知识片段都有 `scope` 和 `userId` 元数据。检索时使用 `scope == 'system' || userId == 当前用户` 的过滤条件，过滤发生在 VectorStore 检索阶段。用户隔离测试已验证用户 A 的查询不会返回用户 B 的私有知识。

### 19.5 为什么需要本地向量降级？

毕业设计演示环境依赖网络和第三方接口，向量服务不可用会导致整个 RAG 功能无法展示。本地降级用于保证基本可用性，正式运行时仍推荐配置专业 Embedding 服务。系统明确区分两种模式，并避免在一个索引中混合不同向量空间。

### 19.6 RAG 会不会把示例简历抄给用户？

系统示例只用于参考结构、表达和量化思路。统一 RAG 模板和关键系统提示词都要求以用户真实资料为准，禁止把参考资料中的经历、技能和数字写成用户事实。资料不足时，简历生成引导会继续向用户提问。

### 19.7 该方案的主要不足是什么？

当前运行时向量库适合中小规模数据，没有实现混合检索和重排序；本地降级向量的语义能力也有限。后续可以在不改变业务调用方式的情况下，将 `VectorStore` 替换为 Redis 或 PGVector，并接入更稳定的 Embedding 服务。

## 20. 主要代码位置

| 内容 | 文件位置 |
| --- | --- |
| Spring AI 版本与依赖 | `ResumeMate-backend/pom.xml`、`ResumeMate-service/pom.xml` |
| RAG 核心服务 | `ResumeMate-service/.../ResumeRagService.java` |
| 向量模型适配 | `ResumeMate-service/.../ResumeRagEmbeddingModel.java` |
| Advisor 创建 | `ResumeMate-service/.../ResumeRagPromptService.java` |
| AI 调用入口 | `ResumeMate-service/.../ResumeAiService.java` |
| RAG 数据访问 | `ResumeMate-persistence/.../ResumeRagRepository.java` |
| 数据表初始化 | `ResumeMate-persistence/.../DatabaseSchemaInitializer.java` |
| RAG 上下文模板 | `ResumeMate-service/src/main/resources/prompts/rag-advisor-user.txt` |
| 应用配置 | `ResumeMate-web/src/main/resources/application.yml` |
| 专项测试 | `ResumeMate-web/src/test/java/.../ResumeRag*Test.java` |

## 21. 参考资料

1. Spring AI Reference，Retrieval Augmented Generation：<https://docs.spring.io/spring-ai/reference/api/retrieval-augmented-generation.html>
2. Spring AI Reference，Advisors API：<https://docs.spring.io/spring-ai/reference/api/advisors.html>
3. Spring AI Reference，Embedding Model API：<https://docs.spring.io/spring-ai/reference/api/embeddings.html>
4. Spring AI Reference，Vector Databases：<https://docs.spring.io/spring-ai/reference/api/vectordbs.html>
