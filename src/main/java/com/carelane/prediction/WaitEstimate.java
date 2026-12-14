package com.carelane.prediction;

import java.util.UUID;

public record WaitEstimate(UUID visitId, String priority, int position, int estimatedWaitMinutes) {}
