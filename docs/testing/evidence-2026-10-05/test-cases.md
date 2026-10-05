# Automated Test Evidence

Generated from parsed JUnit reports. Newest evidence wins when a test was rerun.
No request bodies, keys, passwords, JVM properties or raw logs are exported.

| Group | Total | Passed | Failed | Errors | Skipped |
| --- | ---: | ---: | ---: | ---: | ---: |
| Backend regression | 88 | 88 | 0 | 0 | 0 |
| Frontend regression | 22 | 22 | 0 | 0 | 0 |
| Live AI | 6 | 6 | 0 | 0 | 0 |
| Live jobs | 1 | 1 | 0 | 0 | 0 |

## Cases

| Group | Suite | Test | Seconds | Result | Report Time |
| --- | --- | --- | ---: | --- | --- |
| Backend regression | top.codeflux.resumeMate.persistence.PointRepositoryConcurrencyTest | concurrentSpendsCannotOverdrawAccount | 0.118000 | PASSED | 2026-10-05T11:09:15.9657416+08:00 |
| Backend regression | top.codeflux.resumeMate.persistence.PointRepositoryConcurrencyTest | dailyLimitIsRespectedEvenAfterAnEarlierRepeatableReadSnapshot | 0.214000 | PASSED | 2026-10-05T11:09:15.9657416+08:00 |
| Backend regression | top.codeflux.resumeMate.persistence.PointRepositoryConcurrencyTest | repeatedRewardReferenceIsIdempotentUnderConcurrency | 1.437000 | PASSED | 2026-10-05T11:09:15.9657416+08:00 |
| Backend regression | top.codeflux.resumeMate.persistence.PointRepositoryConcurrencyTest | taskRewardRollsBackTaskMarkerIfCreditFails | 0.799000 | PASSED | 2026-10-05T11:09:15.9657416+08:00 |
| Backend regression | top.codeflux.resumeMate.persistence.ResumeRagRepositoryTest | loadsMostRecentlyUpdatedChunksFirstWhenIndexIsLimited | 0.597000 | PASSED | 2026-10-05T11:09:16.5207175+08:00 |
| Backend regression | top.codeflux.resumeMate.ResumeMateApiIntegrationTest | aiWorkflowEndpointsReturnStructuredResults | 0.251000 | PASSED | 2026-10-05T11:09:45.3721286+08:00 |
| Backend regression | top.codeflux.resumeMate.ResumeMateApiIntegrationTest | apiReturnsStructuredErrorForMissingResume | 0.054000 | PASSED | 2026-10-05T11:09:45.3721286+08:00 |
| Backend regression | top.codeflux.resumeMate.ResumeMateApiIntegrationTest | communityAllowsOtherUsersToInteractWithPublicResumes | 0.806000 | PASSED | 2026-10-05T11:09:45.3721286+08:00 |
| Backend regression | top.codeflux.resumeMate.ResumeMateApiIntegrationTest | communityAndPublicMetadataDoNotBypassContactApproval | 0.717000 | PASSED | 2026-10-05T11:09:45.3721286+08:00 |
| Backend regression | top.codeflux.resumeMate.ResumeMateApiIntegrationTest | communityShowsResumesMadePublicByEditFormToOtherUsers | 4.326000 | PASSED | 2026-10-05T11:09:45.3721286+08:00 |
| Backend regression | top.codeflux.resumeMate.ResumeMateApiIntegrationTest | dashboardAnalyticsExposesCompleteFilterAndChartDimensions | 0.130000 | PASSED | 2026-10-05T11:09:45.3721286+08:00 |
| Backend regression | top.codeflux.resumeMate.ResumeMateApiIntegrationTest | dashboardReturnsStatsAndQuickActions | 0.077000 | PASSED | 2026-10-05T11:09:45.3721286+08:00 |
| Backend regression | top.codeflux.resumeMate.ResumeMateApiIntegrationTest | generatedResumeUsesSavedProfileProjectAndSkills | 0.139000 | PASSED | 2026-10-05T11:09:45.3721286+08:00 |
| Backend regression | top.codeflux.resumeMate.ResumeMateApiIntegrationTest | generationTaskCanOnlyBeReadByItsOwner | 0.130000 | PASSED | 2026-10-05T11:09:45.3721286+08:00 |
| Backend regression | top.codeflux.resumeMate.ResumeMateApiIntegrationTest | helpAssistantUsesRagKnowledgeBase | 0.197000 | PASSED | 2026-10-05T11:09:45.3721286+08:00 |
| Backend regression | top.codeflux.resumeMate.ResumeMateApiIntegrationTest | historyRecordCanBeSavedAndDeleted | 0.069000 | PASSED | 2026-10-05T11:09:45.3721286+08:00 |
| Backend regression | top.codeflux.resumeMate.ResumeMateApiIntegrationTest | invalidGenerationRequestDoesNotChargePointsOrCreateTask | 0.492000 | PASSED | 2026-10-05T11:09:45.3721286+08:00 |
| Backend regression | top.codeflux.resumeMate.ResumeMateApiIntegrationTest | optimizationCannotReadAnotherUsersArchiveOrChargeForTheDeniedRequest | 5.657000 | PASSED | 2026-10-05T11:09:45.3721286+08:00 |
| Backend regression | top.codeflux.resumeMate.ResumeMateApiIntegrationTest | profileAvatarCanBeUploadedWithoutReplacingResumePhoto | 0.068000 | PASSED | 2026-10-05T11:09:45.3721286+08:00 |
| Backend regression | top.codeflux.resumeMate.ResumeMateApiIntegrationTest | profileCanBeLoadedAndSaved | 0.072000 | PASSED | 2026-10-05T11:09:45.3721286+08:00 |
| Backend regression | top.codeflux.resumeMate.ResumeMateApiIntegrationTest | projectCanBeCreatedOptimizedAndDeleted | 0.155000 | PASSED | 2026-10-05T11:09:45.3721286+08:00 |
| Backend regression | top.codeflux.resumeMate.ResumeMateApiIntegrationTest | publicResumeContactAccessRequiresOwnerApproval | 0.404000 | PASSED | 2026-10-05T11:09:45.3721286+08:00 |
| Backend regression | top.codeflux.resumeMate.ResumeMateApiIntegrationTest | referenceDataEndpointsReturnContentForFrontendPages | 0.087000 | PASSED | 2026-10-05T11:09:45.3721286+08:00 |
| Backend regression | top.codeflux.resumeMate.ResumeMateApiIntegrationTest | resumeArchiveCanBeCreatedUpdatedDownloadedAndDeleted | 1.021000 | PASSED | 2026-10-05T11:09:45.3721286+08:00 |
| Backend regression | top.codeflux.resumeMate.ResumeMateApiIntegrationTest | resumeCanBeExportedAsCopyablePdfWithoutBrowserPrint | 7.461000 | PASSED | 2026-10-05T11:09:45.3721286+08:00 |
| Backend regression | top.codeflux.resumeMate.ResumeMateApiIntegrationTest | scannedPdfCanBeUploadedPrivatelyButPublicPreviewFailsClosed | 0.219000 | PASSED | 2026-10-05T11:09:45.3721286+08:00 |
| Backend regression | top.codeflux.resumeMate.ResumeMateApiIntegrationTest | skillCanBeAddedAndExtractedFromTargetRole | 0.071000 | PASSED | 2026-10-05T11:09:45.3721286+08:00 |
| Backend regression | top.codeflux.resumeMate.ResumeMateApiIntegrationTest | uploadedPdfResumePublicThumbnailIsMaskedImage | 0.352000 | PASSED | 2026-10-05T11:09:45.3721286+08:00 |
| Backend regression | top.codeflux.resumeMate.ResumeMateApiIntegrationTest | uploadedResumeCanBeArchivedDownloadedAndReviewed | 0.311000 | PASSED | 2026-10-05T11:09:45.3721286+08:00 |
| Backend regression | top.codeflux.resumeMate.ResumeMateApiIntegrationTest | userOwnedDataIsIsolatedBetweenAccounts | 0.108000 | PASSED | 2026-10-05T11:09:45.3721286+08:00 |
| Backend regression | top.codeflux.resumeMate.ResumeMateAuthIntegrationTest | protectedApisRequireLoginAndAcceptIssuedToken | 0.152000 | PASSED | 2026-10-05T11:09:47.4746938+08:00 |
| Backend regression | top.codeflux.resumeMate.ResumeMateAuthIntegrationTest | registrationCreatesUsableAccount | 0.097000 | PASSED | 2026-10-05T11:09:47.4746938+08:00 |
| Backend regression | top.codeflux.resumeMate.service.AiEnvironmentConfigurationTest | chatKeyUsesBigoEnvironmentVariable | 0.000000 | PASSED | 2026-10-05T11:09:47.5067480+08:00 |
| Backend regression | top.codeflux.resumeMate.service.AiEnvironmentConfigurationTest | embeddingKeyFallsBackToBigoButCanBeOverridden | 0.000000 | PASSED | 2026-10-05T11:09:47.5067480+08:00 |
| Backend regression | top.codeflux.resumeMate.service.AiEnvironmentConfigurationTest | obsoleteEnvironmentVariableDoesNotEnableAi | 0.000000 | PASSED | 2026-10-05T11:09:47.5067480+08:00 |
| Backend regression | top.codeflux.resumeMate.service.BossJobCrawlerServiceTest | budgetExhaustionPreservesAlreadyFoundDetailJobs | 0.413000 | PASSED | 2026-10-05T11:09:47.9859880+08:00 |
| Backend regression | top.codeflux.resumeMate.service.BossJobCrawlerServiceTest | disabledCrawlerReturnsPlatformSearchEntriesInsteadOfEmptyList | 0.000000 | PASSED | 2026-10-05T11:09:47.9859880+08:00 |
| Backend regression | top.codeflux.resumeMate.service.BossJobCrawlerServiceTest | expiredOverallBudgetStopsFurtherNetworkRequests | 0.000000 | PASSED | 2026-10-05T11:09:47.9859880+08:00 |
| Backend regression | top.codeflux.resumeMate.service.BossJobCrawlerServiceTest | jinaReaderDuckDuckGoUrlDoesNotNestReaderEndpoint | 0.000000 | PASSED | 2026-10-05T11:09:47.9859880+08:00 |
| Backend regression | top.codeflux.resumeMate.service.BossJobCrawlerServiceTest | parseApiBodyConvertsBossJobListToRelatedJobs | 0.020000 | PASSED | 2026-10-05T11:09:47.9859880+08:00 |
| Backend regression | top.codeflux.resumeMate.service.BossJobCrawlerServiceTest | parseBingResultsAcceptsCompanyCareerDetailLinks | 0.016000 | PASSED | 2026-10-05T11:09:47.9859880+08:00 |
| Backend regression | top.codeflux.resumeMate.service.BossJobCrawlerServiceTest | parseBingResultsConvertsSearchResultsToRelatedJobs | 0.000000 | PASSED | 2026-10-05T11:09:47.9859880+08:00 |
| Backend regression | top.codeflux.resumeMate.service.BossJobCrawlerServiceTest | parseBingResultsDecodesBingRedirectLinks | 0.000000 | PASSED | 2026-10-05T11:09:47.9859880+08:00 |
| Backend regression | top.codeflux.resumeMate.service.BossJobCrawlerServiceTest | parseDuckDuckGoResultsDecodesRedirectUrl | 0.004000 | PASSED | 2026-10-05T11:09:47.9859880+08:00 |
| Backend regression | top.codeflux.resumeMate.service.BossJobCrawlerServiceTest | parseJinaResultsDecodesDuckDuckGoRedirectLinks | 0.016000 | PASSED | 2026-10-05T11:09:47.9859880+08:00 |
| Backend regression | top.codeflux.resumeMate.service.BossJobCrawlerServiceTest | parseJinaResultsExtractsMarkdownJobLinks | 0.000000 | PASSED | 2026-10-05T11:09:47.9859880+08:00 |
| Backend regression | top.codeflux.resumeMate.service.BossJobCrawlerServiceTest | parseLandingPageJobsExtractsDetailLinksFromSearchPage | 0.016000 | PASSED | 2026-10-05T11:09:47.9859880+08:00 |
| Backend regression | top.codeflux.resumeMate.service.BossJobCrawlerServiceTest | unavailableBossApiStillTriesPublicSearchProviders | 0.000000 | PASSED | 2026-10-05T11:09:47.9859880+08:00 |
| Backend regression | top.codeflux.resumeMate.service.DashboardAnalyticsServiceTest | aggregatesEveryBusinessStatusAndRealResumeDimension | 0.111000 | PASSED | 2026-10-05T11:09:48.1121012+08:00 |
| Backend regression | top.codeflux.resumeMate.service.DashboardAnalyticsServiceTest | appliesStatusAndDepartmentFiltersToTheSameDataset | 0.000000 | PASSED | 2026-10-05T11:09:48.1121012+08:00 |
| Backend regression | top.codeflux.resumeMate.service.NotificationEmailServiceTest | completedResumeIsAttachedAsPdfAndSentOnlyToItsOwner | 0.074000 | PASSED | 2026-10-05T11:09:48.5698773+08:00 |
| Backend regression | top.codeflux.resumeMate.service.NotificationEmailServiceTest | disabledMailDoesNotReadPrivateFilesOrQueryRecipients | 0.000000 | PASSED | 2026-10-05T11:09:48.5698773+08:00 |
| Backend regression | top.codeflux.resumeMate.service.NotificationEmailServiceTest | missingRecipientNeverSendsAnAttachment | 0.000000 | PASSED | 2026-10-05T11:09:48.5698773+08:00 |
| Backend regression | top.codeflux.resumeMate.service.NotificationEmailServiceTest | senderInitializationFailureDoesNotBreakCompletedGeneration | 0.018000 | PASSED | 2026-10-05T11:09:48.5698773+08:00 |
| Backend regression | top.codeflux.resumeMate.service.RagPromptTemplateCoverageTest | businessPromptsDoNotManuallySpliceRagContext | 0.017000 | PASSED | 2026-10-05T11:09:48.5807540+08:00 |
| Backend regression | top.codeflux.resumeMate.service.RagPromptTemplateCoverageTest | jsonRepairPromptIsLoadedFromMaintainedTemplates | 0.000000 | PASSED | 2026-10-05T11:09:48.5807540+08:00 |
| Backend regression | top.codeflux.resumeMate.service.ResilientVectorStoreTest | returnsEmptyContextWhenVectorRetrievalFails | 0.079000 | PASSED | 2026-10-05T11:09:48.6781806+08:00 |
| Backend regression | top.codeflux.resumeMate.service.ResumeGenerationDispatcherTest | duplicateEventDoesNotGenerateOrRefund | 0.002000 | PASSED | 2026-10-05T11:09:49.5544380+08:00 |
| Backend regression | top.codeflux.resumeMate.service.ResumeGenerationDispatcherTest | emailSchedulingFailureDoesNotInvalidateCompletedResume | 0.006000 | PASSED | 2026-10-05T11:09:49.5544380+08:00 |
| Backend regression | top.codeflux.resumeMate.service.ResumeGenerationDispatcherTest | optionalReviewFailureStillLeavesDownloadableResume | 0.016000 | PASSED | 2026-10-05T11:09:49.5544380+08:00 |
| Backend regression | top.codeflux.resumeMate.service.ResumeGenerationDispatcherTest | recoveredTaskContinuesFromSavedResumeInsteadOfGeneratingAgain | 0.026000 | PASSED | 2026-10-05T11:09:49.5544380+08:00 |
| Backend regression | top.codeflux.resumeMate.service.ResumeGenerationDispatcherTest | retryIsClaimableBeforeItIsPublished | 0.036000 | PASSED | 2026-10-05T11:09:49.5544380+08:00 |
| Backend regression | top.codeflux.resumeMate.service.ResumePublicPrivacyServiceTest | sectionHeadingIsNotTreatedAsAPersonsName | 0.016000 | PASSED | 2026-10-05T11:09:49.5946044+08:00 |
| Backend regression | top.codeflux.resumeMate.service.ResumePublicPrivacyServiceTest | uploadedResumeLeadingNameAndContactsAreMaskedWithoutStructuredData | 0.000000 | PASSED | 2026-10-05T11:09:49.5946044+08:00 |
| Backend regression | top.codeflux.resumeMate.service.ResumeRagEmbeddingModelTest | fallsBackToOneStableLocalVectorSpaceWhenFirstRemoteCallFails | 0.218000 | PASSED | 2026-10-05T11:09:49.7904583+08:00 |
| Backend regression | top.codeflux.resumeMate.service.ResumeRagEmbeddingModelTest | refusesToMixLocalVectorsAfterRemoteModeHasBeenSelected | 0.023000 | PASSED | 2026-10-05T11:09:49.7904583+08:00 |
| Backend regression | top.codeflux.resumeMate.service.ResumeRagPromptServiceTest | advisorInjectsRetrievedKnowledgeIntoTheFinalChatClientRequest | 0.175000 | PASSED | 2026-10-05T11:09:50.2608746+08:00 |
| Backend regression | top.codeflux.resumeMate.service.ResumeRagPromptServiceTest | advisorStillCallsChatModelWhenVectorRetrievalIsUnavailable | 0.256000 | PASSED | 2026-10-05T11:09:50.2608746+08:00 |
| Backend regression | top.codeflux.resumeMate.service.ResumeRagPromptServiceTest | preparesOfficialSpringAiQuestionAnswerAdvisor | 0.000000 | PASSED | 2026-10-05T11:09:50.2608746+08:00 |
| Backend regression | top.codeflux.resumeMate.service.ResumeRagServiceTest | createsSearchableVectorsWhenRemoteEmbeddingModelIsUnavailable | 0.136000 | PASSED | 2026-10-05T11:09:51.1556016+08:00 |
| Backend regression | top.codeflux.resumeMate.service.ResumeRagServiceTest | keepsApplicationStartupAvailableWhenRemoteIndexRebuildFails | 0.127000 | PASSED | 2026-10-05T11:09:51.1556016+08:00 |
| Backend regression | top.codeflux.resumeMate.service.ResumeRagServiceTest | keepsPrivateKnowledgeIsolatedByCurrentUser | 0.455000 | PASSED | 2026-10-05T11:09:51.1556016+08:00 |
| Backend regression | top.codeflux.resumeMate.service.ResumeRagServiceTest | seededHelpDescribesMaskedPdfAndContactApprovalInsteadOfObsoletePolicy | 0.179000 | PASSED | 2026-10-05T11:09:51.1556016+08:00 |
| Backend regression | top.codeflux.resumeMate.service.ResumeReviewDispatcherTest | consumerRecoversPendingReviewsAfterRestart | 0.062000 | PASSED | 2026-10-05T11:09:51.5917980+08:00 |
| Backend regression | top.codeflux.resumeMate.service.ResumeReviewDispatcherTest | duplicateEventsOnlyRunOneReview | 0.382000 | PASSED | 2026-10-05T11:09:51.5917980+08:00 |
| Backend regression | top.codeflux.resumeMate.service.ResumeThumbnailServiceTest | imageOnlyPdfRemainsAvailableToOwnerButCannotBePublishedUnmasked | 0.069000 | PASSED | 2026-10-05T11:09:52.0147109+08:00 |
| Backend regression | top.codeflux.resumeMate.service.ResumeThumbnailServiceTest | textPdfProducesADifferentMaskedImageAndRasterizedPdf | 0.355000 | PASSED | 2026-10-05T11:09:52.0147109+08:00 |
| Backend regression | top.codeflux.resumeMate.service.SpringAiTransportIntegrationTest | brokenHttpJsonFailsWithinTheBoundedRequest | 0.043000 | PASSED | 2026-10-05T11:09:55.0394701+08:00 |
| Backend regression | top.codeflux.resumeMate.service.SpringAiTransportIntegrationTest | emptyContentFailsInsteadOfRemainingPending | 0.016000 | PASSED | 2026-10-05T11:09:55.0394701+08:00 |
| Backend regression | top.codeflux.resumeMate.service.SpringAiTransportIntegrationTest | emptyModelObjectIsRepairedInsteadOfAcceptedAsAiResult | 0.030000 | PASSED | 2026-10-05T11:09:55.0394701+08:00 |
| Backend regression | top.codeflux.resumeMate.service.SpringAiTransportIntegrationTest | localOptimizationDirectionsAreNotAutomaticallyApplicable | 0.016000 | PASSED | 2026-10-05T11:09:55.0394701+08:00 |
| Backend regression | top.codeflux.resumeMate.service.SpringAiTransportIntegrationTest | nullModelJsonIsRepairedInsteadOfAcceptedAsAiResult | 0.018000 | PASSED | 2026-10-05T11:09:55.0394701+08:00 |
| Backend regression | top.codeflux.resumeMate.service.SpringAiTransportIntegrationTest | offlineHelpDoesNotPromiseUnmaskedGeneratedResumeSharing | 0.015000 | PASSED | 2026-10-05T11:09:55.0394701+08:00 |
| Backend regression | top.codeflux.resumeMate.service.SpringAiTransportIntegrationTest | optimizationKeepsTheCompleteOriginalForExactReplacement | 0.048000 | PASSED | 2026-10-05T11:09:55.0394701+08:00 |
| Backend regression | top.codeflux.resumeMate.service.SpringAiTransportIntegrationTest | rawNewlineInsideModelJsonIsEscapedWithoutAnotherRequest | 1.294000 | PASSED | 2026-10-05T11:09:55.0394701+08:00 |
| Backend regression | top.codeflux.resumeMate.service.SpringAiTransportIntegrationTest | realSpringAiClientSendsMessagesAndStructuredOutputOptions | 0.006000 | PASSED | 2026-10-05T11:09:55.0394701+08:00 |
| Backend regression | top.codeflux.resumeMate.service.SpringAiTransportIntegrationTest | selectedArchiveAndJdAreIncludedInsteadOfAnotherWorkingResume | 0.054000 | PASSED | 2026-10-05T11:09:55.0394701+08:00 |
| Backend regression | top.codeflux.resumeMate.service.SpringAiTransportIntegrationTest | truncatedModelJsonUsesOneMaintainedRepairPrompt | 0.024000 | PASSED | 2026-10-05T11:09:55.0394701+08:00 |
| Frontend regression | api.test.js | AI requests allow long analysis while status requests have a finite short timeout | 0.001018 | PASSED | 2026-10-05T11:14:58.1031185+08:00 |
| Frontend regression | api.test.js | Authenticated PDF preview carries the token and survives a malformed filename | 0.021429 | PASSED | 2026-10-05T11:14:58.1031185+08:00 |
| Frontend regression | api.test.js | File API errors are readable and expire unauthorized sessions | 0.001570 | PASSED | 2026-10-05T11:14:58.1031185+08:00 |
| Frontend regression | api.test.js | Stalled requests end with a retryable timeout rather than waiting forever | 0.000500 | PASSED | 2026-10-05T11:14:58.1031185+08:00 |
| Frontend regression | api.test.js | Upload lets the browser set the multipart boundary | 0.000929 | PASSED | 2026-10-05T11:14:58.1031185+08:00 |
| Frontend regression | auth-workflow.test.js | Changing the resume or JD invalidates stale optimization suggestions | 0.000234 | PASSED | 2026-10-05T11:14:58.1031185+08:00 |
| Frontend regression | auth-workflow.test.js | Legacy unscoped drafts are not reused by a new account | 0.000290 | PASSED | 2026-10-05T11:14:58.1031185+08:00 |
| Frontend regression | auth-workflow.test.js | Logged-out viewers cannot read an earlier resume draft | 0.000262 | PASSED | 2026-10-05T11:14:58.1031185+08:00 |
| Frontend regression | auth-workflow.test.js | Malformed expiry values cannot create an unlimited login session | 0.000237 | PASSED | 2026-10-05T11:14:58.1031185+08:00 |
| Frontend regression | auth-workflow.test.js | Reading an expired session immediately notifies the application | 0.000408 | PASSED | 2026-10-05T11:14:58.1031185+08:00 |
| Frontend regression | auth-workflow.test.js | Resume, JD, template and suggestions are isolated between accounts | 0.003115 | PASSED | 2026-10-05T11:14:58.1031185+08:00 |
| Frontend regression | generation-tasks.test.js | A failed background task exposes its actual failure reason | 0.000196 | PASSED | 2026-10-05T11:14:58.1031185+08:00 |
| Frontend regression | generation-tasks.test.js | A polling deadline means unknown progress, not a failed background generation | 0.000927 | PASSED | 2026-10-05T11:14:58.1031185+08:00 |
| Frontend regression | generation-tasks.test.js | Leaving the page stops polling and completion callbacks | 0.000184 | PASSED | 2026-10-05T11:14:58.1031185+08:00 |
| Frontend regression | generation-tasks.test.js | Temporary network and server errors are retried without creating another task | 0.001638 | PASSED | 2026-10-05T11:14:58.1031185+08:00 |
| Frontend regression | generation-tasks.test.js | Unauthorized status is not hidden by retrying | 0.000415 | PASSED | 2026-10-05T11:14:58.1031185+08:00 |
| Frontend regression | resume-optimization.test.js | A project suggestion replaces its original in the correct project | 0.001384 | PASSED | 2026-10-05T11:14:58.1031185+08:00 |
| Frontend regression | resume-optimization.test.js | Instruction-only fallback advice never overwrites resume content | 0.000092 | PASSED | 2026-10-05T11:14:58.1031185+08:00 |
| Frontend regression | resume-optimization.test.js | Summary and skill suggestions update their own fields | 0.000860 | PASSED | 2026-10-05T11:14:58.1031185+08:00 |
| Frontend regression | resume-optimization.test.js | Unmatched and ambiguous advice is not pasted into an unrelated field | 0.000119 | PASSED | 2026-10-05T11:14:58.1031185+08:00 |
| Frontend regression | resume-optimization.test.js | Word export includes both work and projects when both exist | 0.000536 | PASSED | 2026-10-05T11:14:58.1031185+08:00 |
| Frontend regression | resume-optimization.test.js | Work experience is rewritten without modifying project experience | 0.000163 | PASSED | 2026-10-05T11:14:58.1031185+08:00 |
| Live AI | top.codeflux.resumeMate.LiveAiWorkflowIT | guidedGenerationFinishesWithReviewedDownloadablePdfAndReusableReview | 82.495000 | PASSED | 2026-10-05T11:19:34.7207429+08:00 |
| Live AI | top.codeflux.resumeMate.LiveAiWorkflowIT | helpAnswerActuallyUsesPrivateRetrievedKnowledge | 1.754000 | PASSED | 2026-10-05T11:19:34.7207429+08:00 |
| Live AI | top.codeflux.resumeMate.LiveAiWorkflowIT | jdAndResumeMatchUseRealModelRatherThanLocalFallback | 82.176000 | PASSED | 2026-10-05T11:19:34.7207429+08:00 |
| Live AI | top.codeflux.resumeMate.LiveAiWorkflowIT | profileIntroductionAndDiagnosisUseRealModel | 14.790000 | PASSED | 2026-10-05T11:19:34.7207429+08:00 |
| Live AI | top.codeflux.resumeMate.LiveAiWorkflowIT | skillsProjectOptimizationAndJobPlanningUseRealModel | 58.055000 | PASSED | 2026-10-05T11:19:34.7207429+08:00 |
| Live AI | top.codeflux.resumeMate.LiveAiWorkflowIT | uploadedPdfIsIndexedAndBackgroundReviewedWithoutBlockingUpload | 31.698000 | PASSED | 2026-10-05T11:19:34.7207429+08:00 |
| Live jobs | top.codeflux.resumeMate.service.LiveJobSearchIT | publicProvidersReturnWithinBudgetAndReportActualDetailCount | 3.982000 | PASSED | 2026-10-05T11:19:38.6095201+08:00 |
