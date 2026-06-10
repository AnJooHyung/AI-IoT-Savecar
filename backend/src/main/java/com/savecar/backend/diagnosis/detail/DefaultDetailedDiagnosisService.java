package com.savecar.backend.diagnosis.detail;

import com.savecar.backend.common.VehicleStatus;
import com.savecar.backend.diagnosis.detail.dto.DetailedDiagnosisAnswerRequest;
import com.savecar.backend.diagnosis.detail.dto.DetailedDiagnosisAnswerResponse;
import com.savecar.backend.diagnosis.detail.dto.DetailedDiagnosisCandidateView;
import com.savecar.backend.diagnosis.detail.dto.DetailedDiagnosisFinalResultView;
import com.savecar.backend.diagnosis.detail.dto.DetailedDiagnosisQuestionView;
import com.savecar.backend.diagnosis.detail.dto.DetailedDiagnosisSessionResponse;
import com.savecar.backend.diagnosis.detail.dto.DetailedDiagnosisStartResponse;
import com.savecar.backend.diagnosis.dto.CauseCandidate;
import com.savecar.backend.gpt.DetailedDiagnosisGptService;
import com.savecar.backend.gpt.dto.DetailedDiagnosisGptAnswerEffect;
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
import org.springframework.stereotype.Service;

@Service
public class DefaultDetailedDiagnosisService implements DetailedDiagnosisService {

    private static final int GPT_MAX_SENSOR_CANDIDATES = 5;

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

        boolean gearIsP = simulatorClient.getLatestControl()
                .map(SimulatorLatestControl::gear)
                .map(gear -> "P".equalsIgnoreCase(gear))
                .orElse(false);
        if (!gearIsP) {
            gearIsP = simulatorClient.getDrivingState()
                    .map(current -> "P".equalsIgnoreCase(current.gear()))
                    .orElse(false);
        }
        if (!gearIsP) {
            throw new DetailedDiagnosisConflictException("Detailed diagnosis can start only when the gear is P.");
        }

        Optional<DetailedDiagnosisSession> existing = detailedDiagnosisSessionService.findByDiagnosisId(diagnosisId);
        if (existing.isPresent() && existing.get().status() == DetailedDiagnosisSessionStatus.IN_PROGRESS) {
            throw new DetailedDiagnosisConflictException("A detailed diagnosis session is already in progress.");
        }

        DiagnosisContext context = diagnosisContextService.findByDiagnosisId(diagnosisId)
                .orElseThrow(() -> new DetailedDiagnosisConflictException("AI diagnosis context is unavailable."));

        Map<String, Double> sensorScores = new LinkedHashMap<>(context.initialEcuScores());
        Map<String, Integer> causeScores = initializeCauseScores(context);
        List<CauseCandidate> rankedCauses = rerankCauses(context.rankedCauses(), causeScores);
        CauseCandidate primaryCause = rankedCauses.isEmpty() ? null : rankedCauses.getFirst();
        CauseCandidate secondaryCause = rankedCauses.size() > 1 ? rankedCauses.get(1) : null;
        DetailedDiagnosisScenarioProfile primaryScenario = DetailedDiagnosisScenarioProfile.fromCause(primaryCause);
        DetailedDiagnosisScenarioProfile secondaryScenario = DetailedDiagnosisScenarioProfile.fromCause(secondaryCause);
        List<DetailedDiagnosisCandidateView> sensorCandidates = toSensorCandidates(sensorScores);
        List<DetailedDiagnosisCandidateView> causeCandidates = toCauseCandidates(rankedCauses);

        DetailedDiagnosisGptStartResponse gptResponse = detailedDiagnosisGptService.startSession(
                new DetailedDiagnosisGptStartRequest(
                        diagnosisId,
                        context.vehicleId(),
                        diagnosisMessage.message(),
                        primaryScenario.normalizedCode(),
                        primaryScenario.label(),
                        secondaryCause == null ? null : secondaryScenario.normalizedCode(),
                        secondaryCause == null ? null : secondaryScenario.label(),
                        rankedCauses,
                        topSensorCandidatesForScenario(sensorCandidates, primaryScenario),
                        primaryScenario.scenarioSpecificSignals(),
                        true
                )
        );

        List<DetailedDiagnosisQuestion> questions = validateQuestions(
                gptResponse.questions(),
                causeScores.keySet(),
                primaryScenario
        );
        DetailedDiagnosisSession session = detailedDiagnosisSessionService.save(new DetailedDiagnosisSession(
                UUID.randomUUID().toString(),
                diagnosisId,
                context.vehicleId(),
                Instant.now(),
                DetailedDiagnosisSessionStatus.IN_PROGRESS,
                0,
                questions,
                List.of(),
                sensorScores,
                causeScores,
                primaryScenario.normalizedCode(),
                primaryScenario.label(),
                rankedCauses,
                null
        ));

        return new DetailedDiagnosisStartResponse(
                session.sessionId(),
                diagnosisId,
                false,
                session.primaryScenarioCode(),
                session.primaryScenarioLabel(),
                sensorCandidates,
                causeCandidates,
                session.questions().stream().map(this::toQuestionView).toList(),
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
        DetailedDiagnosisAnswerEffect answerEffect = currentQuestion.answerEffects()
                .getOrDefault(answerChoice, new DetailedDiagnosisAnswerEffect(Map.of(), Map.of()));

        Map<String, Double> updatedSensorScores = scoreCalculator.applySensorDeltas(session.sensorScores(), answerEffect.sensorScoreDelta());
        Map<String, Integer> updatedCauseScores = scoreCalculator.applyCauseDeltas(session.causeScores(), answerEffect.causeScoreDelta());
        List<CauseCandidate> updatedRankedCauses = rerankCauses(session.rankedCauses(), updatedCauseScores);
        List<DetailedDiagnosisCandidateView> updatedSensorCandidates = toSensorCandidates(updatedSensorScores);
        List<DetailedDiagnosisCandidateView> updatedCauseCandidates = toCauseCandidates(updatedRankedCauses);

        List<DetailedDiagnosisAnswerRecord> answers = new ArrayList<>(session.answers());
        answers.add(new DetailedDiagnosisAnswerRecord(currentQuestion.id(), answerChoice, Instant.now()));

        boolean completed = session.currentQuestionIndex() + 1 >= session.questions().size();
        if (completed) {
            DetailedDiagnosisScenarioProfile primaryScenario = DetailedDiagnosisScenarioProfile.fromRaw(
                    session.primaryScenarioCode(),
                    session.primaryScenarioLabel()
            );
            DetailedDiagnosisGptFinalizeResponse finalizeResponse = detailedDiagnosisGptService.finalizeSession(
                    new DetailedDiagnosisGptFinalizeRequest(
                            diagnosisId,
                            session.vehicleId(),
                            session.primaryScenarioCode(),
                            session.primaryScenarioLabel(),
                            updatedRankedCauses,
                            topSensorCandidatesForScenario(updatedSensorCandidates, primaryScenario),
                            answers.stream()
                                    .map(answer -> new DetailedDiagnosisGptAnswerSummary(answer.questionId(), answer.answer().name()))
                                    .toList(),
                            primaryScenario.scenarioSpecificSignals(),
                            true
                    )
            );

            DetailedDiagnosisFinalResult finalResult = new DetailedDiagnosisFinalResult(
                    session.primaryScenarioCode(),
                    session.primaryScenarioLabel(),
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
                    updatedSensorScores,
                    updatedCauseScores,
                    session.primaryScenarioCode(),
                    session.primaryScenarioLabel(),
                    updatedRankedCauses,
                    finalResult
            ));
            diagnosisHistoryService.markReviewed(diagnosisId);

            return new DetailedDiagnosisAnswerResponse(
                    true,
                    completedSession.sessionId(),
                    completedSession.diagnosisId(),
                    true,
                    completedSession.primaryScenarioCode(),
                    completedSession.primaryScenarioLabel(),
                    updatedSensorCandidates,
                    updatedCauseCandidates,
                    completedSession.questions().stream().map(this::toQuestionView).toList(),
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
                updatedSensorScores,
                updatedCauseScores,
                session.primaryScenarioCode(),
                session.primaryScenarioLabel(),
                updatedRankedCauses,
                null
        ));

        return new DetailedDiagnosisAnswerResponse(
                false,
                progressedSession.sessionId(),
                progressedSession.diagnosisId(),
                false,
                progressedSession.primaryScenarioCode(),
                progressedSession.primaryScenarioLabel(),
                updatedSensorCandidates,
                updatedCauseCandidates,
                progressedSession.questions().stream().map(this::toQuestionView).toList(),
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
                session.primaryScenarioCode(),
                session.primaryScenarioLabel(),
                toSensorCandidates(session.sensorScores()),
                toCauseCandidates(session.rankedCauses()),
                session.questions().stream().map(this::toQuestionView).toList(),
                session.status() == DetailedDiagnosisSessionStatus.COMPLETED ? null : toQuestionView(session.questions().get(session.currentQuestionIndex())),
                session.status() == DetailedDiagnosisSessionStatus.COMPLETED ? session.questions().size() : session.currentQuestionIndex() + 1,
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

        List<DiagnosisEvidenceView> evidence = toSensorCandidates(session.sensorScores()).stream()
                .limit(6)
                .map(candidate -> new DiagnosisEvidenceView(
                        candidate.code(),
                        candidate.label(),
                        candidate.rank() == null ? formatDecimal(candidate.score()) : Integer.toString(candidate.rank()),
                        null,
                        candidate.reason()
                ))
                .toList();

        List<DiagnosisCauseView> causes = session.rankedCauses().stream()
                .map(cause -> new DiagnosisCauseView(
                        cause.code(),
                        cause.label(),
                        toIntScore(cause.score()),
                        cause.rank(),
                        cause.priorityScore(),
                        cause.severityScore(),
                        cause.suspicionScore(),
                        cause.reason(),
                        cause.evidence() == null ? List.of() : cause.evidence(),
                        cause.checkItems() == null ? List.of() : cause.checkItems()
                ))
                .toList();

        List<DiagnosisChecklistItemView> checklist = session.questions().stream()
                .map(question -> new DiagnosisChecklistItemView(question.id(), question.text()))
                .toList();

        DiagnosisCauseView primaryCause = findPrimaryScenarioCause(causes, session.primaryScenarioCode());
        DiagnosisSolutionView solution = session.finalResult() == null
                ? diagnosisMessage.solution()
                : toDashboardSolution(causes, session.finalResult(), session.primaryScenarioCode(), session.primaryScenarioLabel());

        return new DashboardDiagnosisMessage(
                diagnosisMessage.diagnosisId(),
                diagnosisMessage.detectedAt(),
                diagnosisMessage.reviewed(),
                diagnosisMessage.status(),
                diagnosisMessage.triggerType(),
                diagnosisMessage.jobId(),
                primaryCause == null ? session.primaryScenarioLabel() : primaryCause.name(),
                primaryCause == null ? diagnosisMessage.anomalyProbability() : primaryCause.score(),
                session.finalResult() == null ? diagnosisMessage.message() : session.finalResult().finalSummary(),
                evidence,
                causes,
                checklist,
                solution
        );
    }

    private Map<String, Integer> initializeCauseScores(DiagnosisContext context) {
        Map<String, Integer> scores = new LinkedHashMap<>();
        for (CauseCandidate cause : context.rankedCauses()) {
            int score = cause.priorityScore() != null
                    ? cause.priorityScore()
                    : cause.suspicionScore() != null
                    ? cause.suspicionScore()
                    : cause.severityScore() != null
                    ? cause.severityScore()
                    : (int) Math.round(cause.score() == null ? 0.0 : cause.score());
            scores.put(cause.code(), score);
        }
        return scores;
    }

    private List<CauseCandidate> rerankCauses(List<CauseCandidate> baseCauses, Map<String, Integer> causeScores) {
        return baseCauses.stream()
                .map(cause -> {
                    int updatedPriorityScore = clampScore(causeScores.getOrDefault(cause.code(), 0));
                    int basePriorityScore = clampScore(
                            cause.priorityScore() != null
                                    ? cause.priorityScore()
                                    : cause.score() == null
                                    ? 0
                                    : (int) Math.round(cause.score())
                    );
                    int baseSeverityScore = clampScore(
                            cause.severityScore() != null ? cause.severityScore() : basePriorityScore
                    );
                    int delta = updatedPriorityScore - basePriorityScore;
                    int updatedSeverityScore = clampScore(baseSeverityScore + Math.round(delta * 0.6f));
                    int updatedSuspicionScore = clampScore((updatedPriorityScore + updatedSeverityScore) / 2);

                    return new CauseCandidate(
                            cause.code(),
                            cause.label(),
                            (double) updatedPriorityScore,
                            null,
                            updatedPriorityScore,
                            updatedSeverityScore,
                            updatedSuspicionScore,
                            cause.reason(),
                            cause.evidence(),
                            cause.checkItems()
                    );
                })
                .sorted((left, right) -> Integer.compare(
                        causeScores.getOrDefault(right.code(), 0),
                        causeScores.getOrDefault(left.code(), 0)
                ))
                .map(new RankedCauseIndexer()::withRank)
                .toList();
    }

    private List<DetailedDiagnosisQuestion> validateQuestions(
            List<DetailedDiagnosisGptQuestion> rawQuestions,
            Set<String> allowedCauseCodes,
            DetailedDiagnosisScenarioProfile scenarioProfile
    ) {
        if (rawQuestions == null || rawQuestions.size() < 3 || rawQuestions.size() > 5) {
            throw new DetailedDiagnosisConflictException("Detailed diagnosis must contain between 3 and 5 questions.");
        }

        List<DetailedDiagnosisQuestion> questions = new ArrayList<>(rawQuestions.size());
        Set<String> seenIds = new java.util.HashSet<>();
        int scenarioKeywordCount = 0;
        for (DetailedDiagnosisGptQuestion rawQuestion : rawQuestions) {
            if (rawQuestion.id() == null || rawQuestion.id().isBlank() || !seenIds.add(rawQuestion.id())) {
                throw new DetailedDiagnosisConflictException("Question id must be unique and non-blank.");
            }
            if (rawQuestion.text() == null || rawQuestion.text().isBlank()) {
                throw new DetailedDiagnosisConflictException("Question text must not be blank.");
            }
            if (scenarioProfile.containsForbiddenKeyword(rawQuestion.text())) {
                throw new DetailedDiagnosisConflictException("Question text mixes guidance from another scenario.");
            }
            scenarioKeywordCount += scenarioProfile.countRequiredKeywords(rawQuestion.text());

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

            Map<DetailedDiagnosisAnswerChoice, DetailedDiagnosisAnswerEffect> answerEffects = new EnumMap<>(DetailedDiagnosisAnswerChoice.class);
            for (DetailedDiagnosisAnswerChoice choice : DetailedDiagnosisAnswerChoice.values()) {
                DetailedDiagnosisGptAnswerEffect rawEffect = rawQuestion.answerEffects() == null
                        ? null
                        : rawQuestion.answerEffects().get(choice.name());
                Map<String, Integer> causeDelta = new LinkedHashMap<>();
                Map<String, Double> sensorDelta = new LinkedHashMap<>();
                if (rawEffect != null) {
                    if (rawEffect.causeScoreDelta() != null) {
                        rawEffect.causeScoreDelta().forEach((code, value) -> {
                            if (allowedCauseCodes.contains(code) && value != null) {
                                causeDelta.put(code, Math.max(-20, Math.min(20, value)));
                            }
                        });
                    }
                    if (rawEffect.sensorScoreDelta() != null) {
                        rawEffect.sensorScoreDelta().forEach((code, value) -> {
                            if (DetailedDiagnosisFeatureCatalog.trackedFeatures().contains(code) && value != null) {
                                sensorDelta.put(code, Math.max(-20.0, Math.min(20.0, value)));
                            }
                        });
                    }
                }
                answerEffects.put(choice, new DetailedDiagnosisAnswerEffect(Map.copyOf(causeDelta), Map.copyOf(sensorDelta)));
            }

            questions.add(new DetailedDiagnosisQuestion(
                    rawQuestion.id(),
                    rawQuestion.text(),
                    List.copyOf(choices),
                    Map.copyOf(answerEffects)
            ));
        }
        if (scenarioKeywordCount < 2) {
            throw new DetailedDiagnosisConflictException("Question set is not specific enough for the current scenario.");
        }
        return questions;
    }

    private List<DetailedDiagnosisCandidateView> toSensorCandidates(Map<String, Double> sensorScores) {
        List<Map.Entry<String, Double>> sortedEntries = sensorScores.entrySet().stream()
                .filter(entry -> entry.getValue() > 0.0)
                .sorted(Map.Entry.<String, Double>comparingByValue().reversed())
                .toList();

        List<DetailedDiagnosisCandidateView> candidates = new ArrayList<>(sortedEntries.size());
        int rank = 1;
        for (Map.Entry<String, Double> entry : sortedEntries) {
            candidates.add(new DetailedDiagnosisCandidateView(
                    entry.getKey(),
                    DetailedDiagnosisFeatureCatalog.featureLabel(entry.getKey()),
                    roundScore(entry.getValue()),
                    roundScore(entry.getValue()),
                    rank,
                    null,
                    null,
                    null,
                    null,
                    List.of()
            ));
            rank++;
        }
        return candidates;
    }

    private List<DetailedDiagnosisCandidateView> topSensorCandidatesForScenario(
            List<DetailedDiagnosisCandidateView> sensorCandidates,
            DetailedDiagnosisScenarioProfile scenarioProfile
    ) {
        List<DetailedDiagnosisCandidateView> prioritized = sensorCandidates.stream()
                .filter(candidate -> scenarioProfile.scenarioSpecificSignals().contains(candidate.code()))
                .toList();
        if (!prioritized.isEmpty()) {
            return prioritized.stream().limit(GPT_MAX_SENSOR_CANDIDATES).toList();
        }
        return sensorCandidates.stream().limit(GPT_MAX_SENSOR_CANDIDATES).toList();
    }

    private List<DetailedDiagnosisCandidateView> toCauseCandidates(List<CauseCandidate> rankedCauses) {
        return rankedCauses.stream()
                .map(cause -> new DetailedDiagnosisCandidateView(
                        cause.code(),
                        cause.label(),
                        cause.score() == null ? 0.0 : roundScore(cause.score()),
                        cause.score() == null ? 0.0 : roundScore(cause.score()),
                        cause.rank(),
                        cause.priorityScore(),
                        cause.severityScore(),
                        cause.suspicionScore(),
                        cause.reason(),
                        cause.checkItems() == null ? List.of() : cause.checkItems()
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
                finalResult.finalScenarioLabel(),
                finalResult.finalSummary(),
                finalResult.driverExplanation(),
                finalResult.recommendedActions(),
                finalResult.estimatedCost()
        );
    }

    private String formatDecimal(double value) {
        return String.format(Locale.US, "%.1f", value);
    }

    private int toIntScore(Double value) {
        return (int) Math.round(value == null ? 0.0 : value);
    }

    private double roundScore(double value) {
        return Math.round(value * 10.0) / 10.0;
    }

    private int clampScore(int value) {
        return Math.max(0, Math.min(100, value));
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
            DetailedDiagnosisFinalResult finalResult,
            String primaryScenarioCode,
            String primaryScenarioLabel
    ) {
        DiagnosisCauseView primaryCause = findPrimaryScenarioCause(causes, primaryScenarioCode);
        String primaryLabel = primaryCause == null ? primaryScenarioLabel : primaryCause.name();
        int score = primaryCause == null ? 0 : primaryCause.score();
        String maintenanceAdvice = finalResult.recommendedActions() == null || finalResult.recommendedActions().isEmpty()
                ? "상세진단 결과를 기준으로 우선 점검 대상을 정리했습니다."
                : String.join(" / ", finalResult.recommendedActions());
        String recommendedInspection = primaryCause == null || primaryCause.checkItems() == null || primaryCause.checkItems().isEmpty()
                ? "점검 항목을 다시 확인해 주세요."
                : String.join(" / ", primaryCause.checkItems());

        return new DiagnosisSolutionView(
                primaryLabel,
                score,
                finalResult.driverExplanation(),
                maintenanceAdvice,
                recommendedInspection,
                finalResult.estimatedCost(),
                causes.stream().limit(3).map(DiagnosisCauseView::name).toList()
        );
    }

    private DiagnosisCauseView findPrimaryScenarioCause(List<DiagnosisCauseView> causes, String primaryScenarioCode) {
        String normalizedPrimary = DetailedDiagnosisFeatureCatalog.normalizeScenarioCode(primaryScenarioCode);
        return causes.stream()
                .filter(cause -> DetailedDiagnosisFeatureCatalog.normalizeScenarioCode(cause.id()).equals(normalizedPrimary))
                .findFirst()
                .orElseGet(() -> causes.isEmpty() ? null : causes.getFirst());
    }

    private static final class RankedCauseIndexer {
        private int index = 0;

        private CauseCandidate withRank(CauseCandidate candidate) {
            index++;
            return new CauseCandidate(
                    candidate.code(),
                    candidate.label(),
                    candidate.score(),
                    index,
                    candidate.priorityScore(),
                    candidate.severityScore(),
                    candidate.suspicionScore(),
                    candidate.reason(),
                    candidate.evidence(),
                    candidate.checkItems()
            );
        }
    }
}
