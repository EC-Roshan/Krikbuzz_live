package com.krikbuzz.live.prediction;

import com.krikbuzz.live.auth.AuthPrincipal;
import com.krikbuzz.live.prediction.PredictionDtos.PredictionRequest;
import com.krikbuzz.live.prediction.PredictionDtos.PredictionResponse;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/matches")
public class PredictionController {

    private final PredictionService predictionService;

    public PredictionController(PredictionService predictionService) {
        this.predictionService = predictionService;
    }

    @PostMapping("/{id}/predictions")
    public ResponseEntity<PredictionResponse> submitPrediction(
            @PathVariable("id") String matchId,
            @AuthenticationPrincipal AuthPrincipal principal,
            @Valid @RequestBody PredictionRequest request
    ) {
        PredictionResponse response = predictionService.submitPrediction(matchId, principal.userId(), request);
        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }
}
