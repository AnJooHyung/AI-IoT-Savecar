package com.savecar.backend.diagnosis.detail;

import com.savecar.backend.common.VehicleStatus;
import com.savecar.backend.diagnosis.detail.dto.DetailedDiagnosisAnswerRequest;
import com.savecar.backend.diagnosis.detail.dto.DetailedDiagnosisAnswerResponse;
import com.savecar.backend.diagnosis.detail.dto.DetailedDiagnosisCandidateView;
import com.savecar.backend.diagnosis.detail.dto.DetailedDiagnosisFinalResultView;
import com.savecar.backend.diagnosis.detail.dto.DetailedDiagnosisQuestionView;
import com.savecar.backend.diagnosis.detail.dto.DetailedDiagnosisSessionResponse;
import com.savecar.backend.diagnosis.detail.dto.DetailedDiagnosisStartResponse;
import com.savecar.backend.gpt.DetailedDiagnosisGptService;
import com.savecar.backend.gpt.dto.DetailedDiagnosisGptAnswerSummary;
import com.savecar.backend.gpt.dto.DetailedDiagnosisGptFinalizeRequest;
import com.savecar.backend.gpt.dto.DetailedDiagnosisGptFinalizeResponse;
import com.savecar.backend.gpt.dto.DetailedDiagnosisGptQuestion;
import com.savecar.backend.gpt.dto.DetailedDiagnosisGptStartRequest;
import com.savecar.backend.gpt.dto.DetailedDiagnosisGptStartResponse;
import com.savecar.backend.history.DiagnosisHistoryService;
import com.savecar.backend.simulator.client.SimulatorClient;
import com.savecar.backend.simulator.dto.SimulatorLatestControl;
import com.savecar.backend.websocket.DashboardDiagnosisMessage;
import com.savecar.backend.websocket.DiagnosisCauseView;
import com.savecar.backend.websocket.DiagnosisChecklistItemView;
import com.savecar.backend.websocket.DiagnosisEvidenceView;
import com.savecar.backend.websocket.DiagnosisSolutionView;
import java.time.Instant;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;

@Service
public class DefaultDetailedDiagnosisService implements DetailedDiagnosisService {

    private static final double ECU_DELTA_MIN = -0.20;
    private static final double ECU_DELTA_MAX = 0.20;
    private static final int GPT_MAX_ECU_CANDIDATES = 5;

    private final DiagnosisHistoryService diagnosisHistoryService;
    private final DiagnosisContextService diagnosisContextService;
    private final DetailedDiagnosisSessionService detailedDiagnosisSessionService;
    private final DetailedDiagnosisScoreCalculator scoreCalculator;
    private final DetailedDiagnosisGptService detailedDiagnosisGptService;
    private final SimulatorClient simulatorClient;

    public DefaultDetailedDiagnosisService(
            DiagnosisHistoryService diagnosisHistoryService,
            DiagnosisContextService diagnosisContextService,
            DetailedDiagnosisSessionService detailedDiagnosisSessionService,
            DetailedDiagnosisScoreCalculator scoreCalculator,
            DetailedDiagnosisGptService detailedDiagnosisGptService,
            SimulatorClient simulatorClient
    ) {
        this.diagnosisHistoryService = diagnosisHistoryService;
        this.diagnosisContextService = diagnosisContextService;
        this.detailedDiagnosisSessionService = detailedDiagnosisSessionService;
        this.scoreCalculator = scoreCalculator;
        this.detailedDiagnosisGptService = detailedDiagnosisGptService;
        this.simulatorClient = simulatorClient;
    }

    @Override
    public DetailedDiagnosisStartResponse startSession(String diagnosisId) {
        DashboardDiagnosisMessage diagnosisMessage = diagnosisHistoryService.findByDiagnosisId(diagnosisId)
                .orElseThrow(() -> new DetailedDiagnosisNotFoundException("Diagnosis history was not found."));

        if (diagnosisMessage.status() != VehicleStatus.WATCH) {
            throw new DetailedDiagnosisConflictException("Detailed diagnosis is available only for WATCH results.");
        }
        if (diagnosisMessage.reviewed()) {
            throw new DetailedDiagnosisConflictException("This diagnosis is already reviewed.");
        }

        SimulatorLatestControl latestControl = simulatorClient.getLatestControl()
                .orElseThrow(() -> new DetailedDiagnosisConflictException("Latest gear state is unavailable."));
        if (!"P".equalsIgnoreCase(latestControl.gear())) {
            throw new DetailedDiagnosisConflictException("Detailed diagnosis can start only when the gear is P.");
        }

        Optional<DetailedDiagnosisSession> existing = detailedDiagnosisSessionService.findByDiagnosisId(diagnosisId);
        if (existing.isPresent() && existing.get().status() == DetailedDiagnosisSessionStatus.IN_PROGRESS) {
            throw new DetailedDiagnosisConflictException("A detailed diagnosis session is already in progress.");
        }

        DiagnosisContext context = diagnosisContextService.findByDiagnosisId(diagnosisId)
                .orElseThrow(() -> new DetailedDiagnosisConflictException("AI diagnosis context is unavailable."));

        Map<String, Double> ecuScores = new LinkedHashMap<>(context.initialEcuScores());
        Map<String, Double> ecuProbabilities = scoreCalculator.normalizeEcuProbabilities(ecuScores);
        Map<String, Double> scenarioScores = scoreCalculator.calculateScenarioScores(ecuProbabilities);
        Map<String, Double> scenarioProbabilities = scoreCalculator.normalizeScenarioProbabilities(scenarioScores);
        List<DetailedDiagnosisCandidateView> ecuCandidates = topEcuCandidates(ecuProbabilities);
        List<DetailedDiagnosisCandidateView> scenarioCandidates = toScenarioCandidates(scenarioProbabilities);

        DetailedDiagnosisGptStartResponse gptResponse = detailedDiagnosisGptService.startSession(
                new DetailedDiagnosisGptStartRequest(
                        diagnosisId,
                        context.vehicleId(),
                        ecuCandidates,
                        scenarioCandidates
                )
        );

        List<DetailedDiagnosisQuestion> questions = validateQuestions(gptResponse.questions());
        DetailedDiagnosisSession session = detailedDiagnosisSessionService.save(new DetailedDiagnosisSession(
                UUID.randomUUID().toString(),
                diagnosisId,
                context.vehicleId(),
                Instant.now(),
                DetailedDiagnosisSessionStatus.IN_PROGRESS,
                0,
                questions,
                List.of(),
                ecuScores,
                ecuProbabilities,
                scenarioScores,
                scenarioProbabilities,
                null
        ));

        return new DetailedDiagnosisStartResponse(
                session.sessionId(),
                diagnosisId,
                false,
                toFeatureCandidates(session.ecuProbabilities()),
                scenarioCandidates,
                toQuestionView(session.questions().getFirst()),
                1,
                session.questions().size()
        );
    }

    @Override
    public DetailedDiagnosisAnswerResponse answerQuestion(String diagnosisId, DetailedDiagnosisAnswerRequest request) {
        DetailedDiagnosisSession session = detailedDiagnosisSessionService.findByDiagnosisId(diagnosisId)
                .orElseThrow(() -> new DetailedDiagnosisNotFoundException("Detailed diagnosis session was not found."));

        if (!Objects.equals(session.sessionId(), request.sessionId())) {
            throw new DetailedDiagnosisConflictException("Session id does not match the current diagnosis session.");
        }
        if (session.status() == DetailedDiagnosisSessionStatus.COMPLETED) {
            throw new DetailedDiagnosisConflictException("This detailed diagnosis session is already completed.");
        }

        DetailedDiagnosisQuestion currentQuestion = session.questions().get(session.currentQuestionIndex());
        if (!Objects.equals(currentQuestion.id(), request.questionId())) {
            throw new DetailedDiagnosisConflictException("The submitted question id is not the current step.");
        }

        DetailedDiagnosisAnswerChoice answerChoice = DetailedDiagnosisAnswerChoice.valueOf(request.answer());
        Map<String, Double> ecuDeltas = currentQuestion.answerEffects().getOrDefault(answerChoice, Map.of());

        Map<String, Double> updatedEcuScores = scoreCalculator.applyEcuDeltas(session.ecuScores(), ecuDeltas);
        Map<String, Double> updatedEcuProbabilities = scoreCalculator.normalizeEcuProbabilities(updatedEcuScores);
        Map<String, Double> updatedScenarioScores = scoreCalculator.calculateScenarioScores(updatedEcuProbabilities);
        Map<String, Double> updatedScenarioProbabilities = scoreCalculator.normalizeScenarioProbabilities(updatedScenarioScores);
        List<DetailedDiagnosisCandidateView> updatedFeatureCandidates = toFeatureCandidates(updatedEcuProbabilities);
        List<DetailedDiagnosisCandidateView> updatedScenarioCandidates = toScenarioCandidates(updatedScenarioProbabilities);

        List<DetailedDiagnosisAnswerRecord> answers = new ArrayList<>(session.answers());
        answers.add(new DetailedDiagnosisAnswerRecord(currentQuestion.id(), answerChoice, Instant.now()));

        boolean completed = session.currentQuestionIndex() + 1 >= session.questions().size();
        if (completed) {
            DetailedDiagnosisGptFinalizeResponse finalizeResponse = detailedDiagnosisGptService.finalizeSession(
                    new DetailedDiagnosisGptFinalizeRequest(
                            diagnosisId,
                            session.vehicleId(),
                            topEcuCandidates(updatedEcuProbabilities),
                            updatedScenarioCandidates,
                            answers.stream()
                                    .map(answer -> new DetailedDiagnosisGptAnswerSummary(answer.questionId(), answer.answer().name()))
                                    .toList()
                    )
            );

            String finalScenario = topScenario(updatedScenarioProbabilities);
            DetailedDiagnosisFinalResult finalResult = new DetailedDiagnosisFinalResult(
                    finalScenario,
                    finalizeResponse.finalSummary(),
                    finalizeResponse.driverExplanation(),
                    finalizeResponse.recommendedActions(),
                    finalizeResponse.estimatedCost()
            );

            DetailedDiagnosisSession completedSession = detailedDiagnosisSessionService.save(new DetailedDiagnosisSession(
                    session.sessionId(),
                    session.diagnosisId(),
                    session.vehicleId(),
                    session.startedAt(),
                    DetailedDiagnosisSessionStatus.COMPLETED,
                    session.questions().size(),
                    session.questions(),
                    List.copyOf(answers),
                    updatedEcuScores,
                    updatedEcuProbabilities,
                    updatedScenarioScores,
                    updatedScenarioProbabilities,
                    finalResult
            ));
            diagnosisHistoryService.markReviewed(diagnosisId);

            return new DetailedDiagnosisAnswerResponse(
                    true,
                    completedSession.sessionId(),
                    completedSession.diagnosisId(),
                    true,
                    updatedFeatureCandidates,
                    updatedScenarioCandidates,
                    null,
                    completedSession.questions().size(),
                    completedSession.questions().size(),
                    toFinalResultView(completedSession.finalResult())
            );
        }

        DetailedDiagnosisSession progressedSession = detailedDiagnosisSessionService.save(new DetailedDiagnosisSession(
                session.sessionId(),
                session.diagnosisId(),
                session.vehicleId(),
                session.startedAt(),
                DetailedDiagnosisSessionStatus.IN_PROGRESS,
                session.currentQuestionIndex() + 1,
                session.questions(),
                List.copyOf(answers),
                updatedEcuScores,
                updatedEcuProbabilities,
                updatedScenarioScores,
                updatedScenarioProbabilities,
                null
        ));

        return new DetailedDiagnosisAnswerResponse(
                false,
                progressedSession.sessionId(),
                progressedSession.diagnosisId(),
                false,
                updatedFeatureCandidates,
                updatedScenarioCandidates,
                toQuestionView(progressedSession.questions().get(progressedSession.currentQuestionIndex())),
                progressedSession.currentQuestionIndex() + 1,
                progressedSession.questions().size(),
                null
        );
    }

    @Override
    public DetailedDiagnosisSessionResponse getSession(String diagnosisId) {
        DetailedDiagnosisSession session = detailedDiagnosisSessionService.findByDiagnosisId(diagnosisId)
                .orElseThrow(() -> new DetailedDiagnosisNotFoundException("Detailed diagnosis session was not found."));

        boolean reviewed = diagnosisHistoryService.findByDiagnosisId(diagnosisId)
                .map(DashboardDiagnosisMessage::reviewed)
                .orElse(false);

        return new DetailedDiagnosisSessionResponse(
                session.sessionId(),
                session.diagnosisId(),
                session.status() == DetailedDiagnosisSessionStatus.COMPLETED,
                reviewed,
                toFeatureCandidates(session.ecuProbabilities()),
                toScenarioCandidates(session.scenarioProbabilities()),
                session.status() == DetailedDiagnosisSessionStatus.COMPLETED
                        ? null
                        : toQuestionView(session.questions().get(session.currentQuestionIndex())),
                session.status() == DetailedDiagnosisSessionStatus.COMPLETED
                        ? session.questions().size()
                        : session.currentQuestionIndex() + 1,
                session.questions().size(),
                session.finalResult() == null ? null : toFinalResultView(session.finalResult())
        );
    }

    @Override
    public DashboardDiagnosisMessage enrichDiagnosisDetail(DashboardDiagnosisMessage diagnosisMessage) {
        if (diagnosisMessage.status() != VehicleStatus.WATCH) {
            return diagnosisMessage;
        }

        DetailedDiagnosisSession session = detailedDiagnosisSessionService.findByDiagnosisId(diagnosisMessage.diagnosisId())
                .orElseGet(() -> startSessionIfPossible(diagnosisMessage.diagnosisId()).orElse(null));
        if (session == null) {
            return diagnosisMessage;
        }

        DiagnosisContext context = diagnosisContextService.findByDiagnosisId(diagnosisMessage.diagnosisId()).orElse(null);
        List<DiagnosisEvidenceView> evidence = buildDetailedEvidence(session, context);

        List<DiagnosisCauseView> causes = toScenarioCandidates(session.scenarioProbabilities()).stream()
                .map(candidate -> new DiagnosisCauseView(
                        candidate.code(),
                        candidate.label(),
                        toIntegerPercentage(candidate.probability())
                ))
                .toList();
        DiagnosisCauseView primaryCause = causes.isEmpty() ? null : causes.getFirst();

        List<DiagnosisChecklistItemView> checklist = session.questions().stream()
                .map(question -> new DiagnosisChecklistItemView(question.id(), question.text()))
                .toList();

        DiagnosisSolutionView solution = session.finalResult() == null
                ? diagnosisMessage.solution()
                : toDashboardSolution(causes, session.finalResult());
        String dynamicTitle = primaryCause == null ? diagnosisMessage.title() : primaryCause.name();
        Integer dynamicProbability = primaryCause == null
                ? diagnosisMessage.anomalyProbability()
                : primaryCause.probability();
        String dynamicMessage = session.finalResult() == null
                ? diagnosisMessage.message()
                : session.finalResult().finalSummary();

        return new DashboardDiagnosisMessage(
                diagnosisMessage.diagnosisId(),
                diagnosisMessage.detectedAt(),
                diagnosisMessage.reviewed(),
                diagnosisMessage.status(),
                diagnosisMessage.triggerType(),
                diagnosisMessage.jobId(),
                dynamicTitle,
                dynamicProbability,
                dynamicMessage,
                evidence.isEmpty() ? diagnosisMessage.evidence() : evidence,
                causes.isEmpty() ? diagnosisMessage.causes() : causes,
                checklist.isEmpty() ? diagnosisMessage.checklist() : checklist,
                solution
        );
    }

    private List<DetailedDiagnosisQuestion> validateQuestions(List<DetailedDiagnosisGptQuestion> rawQuestions) {
        if (rawQuestions == null || rawQuestions.size() < 3 || rawQuestions.size() > 5) {
            throw new DetailedDiagnosisConflictException("Detailed diagnosis must contain between 3 and 5 questions.");
        }

        Set<String> seenIds = rawQuestions.stream()
                .map(DetailedDiagnosisGptQuestion::id)
                .collect(Collectors.toSet());
        if (seenIds.size() != rawQuestions.size()) {
            throw new DetailedDiagnosisConflictException("Question ids must be unique inside a session.");
        }

        List<DetailedDiagnosisQuestion> questions = new ArrayList<>(rawQuestions.size());
        for (DetailedDiagnosisGptQuestion rawQuestion : rawQuestions) {
            if (rawQuestion.id() == null || rawQuestion.id().isBlank()) {
                throw new DetailedDiagnosisConflictException("Question id must not be blank.");
            }
            if (rawQuestion.text() == null || rawQuestion.text().isBlank()) {
                throw new DetailedDiagnosisConflictException("Question text must not be blank.");
            }
            if (rawQuestion.choices() == null || rawQuestion.choices().isEmpty()) {
                throw new DetailedDiagnosisConflictException("Question choices must not be empty.");
            }

            List<DetailedDiagnosisAnswerChoice> choices = rawQuestion.choices().stream()
                    .map(String::trim)
                    .map(DetailedDiagnosisAnswerChoice::valueOf)
                    .distinct()
                    .toList();

            if (!choices.containsAll(List.of(
                    DetailedDiagnosisAnswerChoice.YES,
                    DetailedDiagnosisAnswerChoice.NO,
                    DetailedDiagnosisAnswerChoice.UNKNOWN
            ))) {
                throw new DetailedDiagnosisConflictException("Choices must include YES, NO, and UNKNOWN.");
            }

            Map<DetailedDiagnosisAnswerChoice, Map<String, Double>> answerEffects = new EnumMap<>(DetailedDiagnosisAnswerChoice.class);
            for (DetailedDiagnosisAnswerChoice choice : DetailedDiagnosisAnswerChoice.values()) {
                Map<String, Double> validated = new LinkedHashMap<>();
                Map<String, Double> rawEffects = rawQuestion.answerEffects() == null
                        ? Map.of()
                        : rawQuestion.answerEffects().getOrDefault(choice.name(), Map.of());

                for (Map.Entry<String, Double> entry : rawEffects.entrySet()) {
                    if (!DetailedDiagnosisFeatureCatalog.trackedFeatures().contains(entry.getKey())) {
                        continue;
                    }
                    validated.put(entry.getKey(), clamp(entry.getValue(), ECU_DELTA_MIN, ECU_DELTA_MAX));
                }
                answerEffects.put(choice, Map.copyOf(validated));
            }

            questions.add(new DetailedDiagnosisQuestion(
                    rawQuestion.id(),
                    rawQuestion.text(),
                    List.copyOf(choices),
                    Map.copyOf(answerEffects)
            ));
        }
        return questions;
    }

    private List<DetailedDiagnosisCandidateView> toFeatureCandidates(Map<String, Double> probabilities) {
        return probabilities.entrySet().stream()
                .filter(entry -> entry.getValue() > 0.0)
                .sorted(Map.Entry.<String, Double>comparingByValue().reversed())
                .map(entry -> new DetailedDiagnosisCandidateView(
                        entry.getKey(),
                        DetailedDiagnosisFeatureCatalog.featureLabel(entry.getKey()),
                        toPercentage(entry.getValue())
                ))
                .toList();
    }

    private List<DetailedDiagnosisCandidateView> topEcuCandidates(Map<String, Double> probabilities) {
        return toFeatureCandidates(probabilities).stream()
                .limit(GPT_MAX_ECU_CANDIDATES)
                .toList();
    }

    private List<DetailedDiagnosisCandidateView> toScenarioCandidates(Map<String, Double> probabilities) {
        return probabilities.entrySet().stream()
                .sorted(Map.Entry.<String, Double>comparingByValue().reversed())
                .map(entry -> new DetailedDiagnosisCandidateView(
                        entry.getKey(),
                        DetailedDiagnosisFeatureCatalog.scenarioLabel(entry.getKey()),
                        toPercentage(entry.getValue())
                ))
                .toList();
    }

    private DetailedDiagnosisQuestionView toQuestionView(DetailedDiagnosisQuestion question) {
        return new DetailedDiagnosisQuestionView(
                question.id(),
                question.text(),
                question.choices().stream().map(Enum::name).toList()
        );
    }

    private DetailedDiagnosisFinalResultView toFinalResultView(DetailedDiagnosisFinalResult finalResult) {
        return new DetailedDiagnosisFinalResultView(
                finalResult.finalScenario(),
                DetailedDiagnosisFeatureCatalog.scenarioLabel(finalResult.finalScenario()),
                finalResult.finalSummary(),
                finalResult.driverExplanation(),
                finalResult.recommendedActions(),
                finalResult.estimatedCost()
        );
    }

    private String topScenario(Map<String, Double> scenarioProbabilities) {
        return scenarioProbabilities.entrySet().stream()
                .max(Map.Entry.comparingByValue())
                .map(Map.Entry::getKey)
                .orElse(DetailedDiagnosisFeatureCatalog.COOLING);
    }

    private double toPercentage(double value) {
        return Math.round(value * 1000.0) / 10.0;
    }

    private int toIntegerPercentage(double value) {
        return (int) Math.round(value);
    }

    private List<DiagnosisEvidenceView> buildDetailedEvidence(
            DetailedDiagnosisSession session,
            DiagnosisContext context
    ) {
        return toFeatureCandidates(session.ecuProbabilities()).stream()
                .map(candidate -> toEvidenceView(candidate, session, context))
                .toList();
    }

    private DiagnosisEvidenceView toEvidenceView(
            DetailedDiagnosisCandidateView candidate,
            DetailedDiagnosisSession session,
            DiagnosisContext context
    ) {
        double score = session.ecuScores().getOrDefault(candidate.code(), 0.0);
        double errorValue = context == null
                ? score
                : context.featureErrors().getOrDefault(candidate.code(), score);
        Double thresholdValue = context == null
                ? null
                : context.featureThresholds().get(candidate.code());
        double deltaValue = thresholdValue == null ? score : Math.max(0.0, errorValue - thresholdValue);

        return new DiagnosisEvidenceView(
                candidate.code(),
                candidate.label(),
                formatDecimal(errorValue),
                thresholdValue == null ? "AI error" : "기준값 " + formatDecimal(thresholdValue),
                thresholdValue == null
                        ? "질문 반영 점수 " + formatDecimal(score)
                        : "기준 대비 차이 " + formatDecimal(deltaValue)
        );
    }

    private String formatDecimal(double value) {
        return String.format(Locale.US, "%.2f", value);
    }

    private double clamp(double value, double min, double max) {
        return Math.max(min, Math.min(max, value));
    }

    private Optional<DetailedDiagnosisSession> startSessionIfPossible(String diagnosisId) {
        try {
            startSession(diagnosisId);
            return detailedDiagnosisSessionService.findByDiagnosisId(diagnosisId);
        } catch (DetailedDiagnosisConflictException | DetailedDiagnosisNotFoundException exception) {
            return Optional.empty();
        }
    }

    private DiagnosisSolutionView toDashboardSolution(
            List<DiagnosisCauseView> causes,
            DetailedDiagnosisFinalResult finalResult
    ) {
        DiagnosisCauseView primaryCause = causes.isEmpty() ? null : causes.getFirst();
        String primaryLabel = primaryCause == null
                ? DetailedDiagnosisFeatureCatalog.scenarioLabel(finalResult.finalScenario())
                : primaryCause.name();
        Integer probability = primaryCause == null ? 0 : primaryCause.probability();
        String actions = finalResult.recommendedActions() == null || finalResult.recommendedActions().isEmpty()
                ? "상세 진단 결과를 기반으로 정비 점검을 권장합니다."
                : String.join(" / ", finalResult.recommendedActions());

        return new DiagnosisSolutionView(
                primaryLabel,
                probability,
                finalResult.driverExplanation(),
                actions,
                actions,
                finalResult.estimatedCost(),
                causes.stream().limit(3).map(DiagnosisCauseView::name).toList()
        );
    }
}
