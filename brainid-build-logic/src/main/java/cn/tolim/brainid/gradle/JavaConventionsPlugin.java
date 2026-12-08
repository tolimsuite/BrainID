package cn.tolim.brainid.gradle;

import org.gradle.api.JavaVersion;
import org.gradle.api.Plugin;
import org.gradle.api.Project;
import org.gradle.api.plugins.JavaPluginExtension;
import org.gradle.api.tasks.testing.Test;
import org.gradle.jvm.toolchain.JavaLanguageVersion;

public final class JavaConventionsPlugin implements Plugin<Project> {

    @Override
    public void apply(Project project) {
        project.getPluginManager().apply("java-library");
        project.getExtensions().getByType(JavaPluginExtension.class).toolchain(toolchain ->
                toolchain.getLanguageVersion().set(JavaLanguageVersion.of(25)));
        project.getTasks().withType(Test.class).configureEach(test -> test.useJUnitPlatform());
    }
}