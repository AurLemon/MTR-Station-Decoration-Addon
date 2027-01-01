package top.mcmtr.render;

public record StandingSignRenderTuning(
		float yawCorrectionDegrees,
		float translateX,
		float translateY,
		float translateZ,
		float frontDepthNudge,
		float backDepthNudge,
		boolean renderBackText) {

	private static final StandingSignRenderTuning DEFAULT = new StandingSignRenderTuning(0F, 0F, 0F, 0F, -0.00625F, -0.00625F, true);
	private static final StandingSignRenderTuning CALIBRATION = DEFAULT;

	public static StandingSignRenderTuning active() {
		return switch (StandingSignRenderGeneratedPreset.ACTIVE) {
			case "calibration" -> CALIBRATION;
			default -> DEFAULT;
		};
	}
}
