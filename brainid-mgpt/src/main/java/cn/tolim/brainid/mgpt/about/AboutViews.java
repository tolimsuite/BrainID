package cn.tolim.brainid.mgpt.about;

import java.util.List;

public final class AboutViews {

    private AboutViews() {
    }

    public record AboutView(
            String product,
            String edition,
            String version,
            String apiVersion,
            RuntimeView runtime,
            List<FeatureView> features) {
    }

    public record RuntimeView(
            String javaVersion,
            String javaVendor,
            String springBootVersion,
            String operatingSystem) {
    }

    public record FeatureView(
            String key,
            String category) {
    }
}