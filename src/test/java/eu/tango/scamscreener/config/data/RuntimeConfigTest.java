package eu.tango.scamscreener.config.data;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class RuntimeConfigTest {
    @Test
    void trainingUploadRetrySettingsUseDefaultsAndClampInvalidValues() {
        RuntimeConfig config = new RuntimeConfig();

        assertEquals(3, config.trainingUploadRetryCount());
        assertEquals(30, config.trainingUploadRetryDelaySeconds());

        config.setTrainingUploadRetryCount(-4);
        config.setTrainingUploadRetryDelaySeconds(0);

        assertEquals(0, config.trainingUploadRetryCount());
        assertEquals(1, config.trainingUploadRetryDelaySeconds());
    }

    @Test
    void autoCaptureIsOffAsSoonAsOneOfItsTwoSettingsIsOff() {
        RuntimeConfig config = new RuntimeConfig();
        assertEquals(AutoCaptureAlertLevel.MEDIUM, config.effectiveAutoCaptureLevel());

        config.review().setCaptureEnabled(false);
        assertEquals(AutoCaptureAlertLevel.OFF, config.effectiveAutoCaptureLevel());

        config.review().setCaptureEnabled(true);
        config.alerts().setAutoCaptureLevel(AutoCaptureAlertLevel.OFF);
        assertEquals(AutoCaptureAlertLevel.OFF, config.effectiveAutoCaptureLevel());
    }
}
