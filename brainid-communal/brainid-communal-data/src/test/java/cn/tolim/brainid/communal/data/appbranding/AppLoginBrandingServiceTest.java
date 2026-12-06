package cn.tolim.brainid.communal.data.appbranding;

import cn.tolim.brainid.communal.core.error.ValidationException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class AppLoginBrandingServiceTest {

    private AppLoginBrandingRepository repository;

    private AppLoginBrandingService service;

    @BeforeEach
    void setUp() {
        repository = mock(AppLoginBrandingRepository.class);
        service = new AppLoginBrandingService(repository);
    }

    @Test
    void saveNormalizesWhitespaceColorsAndBlankFields() {
        AppLoginBranding saved = service.save("inst-1", "app-1", "admin",
                new AppLoginBrandingDraft("  Portal  ", "  https://cdn.example.com/logo.svg  ",
                        " #AABBCC ", "", "  Powered by BrainID  ", "   "));

        ArgumentCaptor<AppLoginBranding> captured =
                ArgumentCaptor.forClass(AppLoginBranding.class);
        verify(repository).upsert(captured.capture());
        AppLoginBranding stored = captured.getValue();
        assertThat(stored).isSameAs(saved);
        assertThat(stored.appId()).isEqualTo("app-1");
        assertThat(stored.instId()).isEqualTo("inst-1");
        assertThat(stored.displayName()).isEqualTo("Portal");
        assertThat(stored.logoUrl()).isEqualTo("https://cdn.example.com/logo.svg");
        assertThat(stored.backgroundColor()).isEqualTo("#aabbcc");
        assertThat(stored.primaryColor()).isNull();
        assertThat(stored.footerText()).isEqualTo("Powered by BrainID");
        assertThat(stored.customCss()).isNull();
        assertThat(stored.updatedBy()).isEqualTo("admin");
        assertThat(stored.updatedDate()).isNotNull();
    }

    @Test
    void saveAcceptsImageDataUrls() {
        AppLoginBranding saved = service.save("inst-1", "app-1", "admin",
                new AppLoginBrandingDraft(null, "data:image/svg+xml;base64,PHN2Zy8+",
                        null, null, null, null));

        assertThat(saved.logoUrl()).isEqualTo("data:image/svg+xml;base64,PHN2Zy8+");
    }

    @Test
    void saveRejectsColorsThatAreNotHex() {
        assertThatThrownBy(() -> service.save("inst-1", "app-1", "admin",
                new AppLoginBrandingDraft(null, null, "red;background:url(evil)",
                        null, null, null)))
                .isInstanceOf(ValidationException.class)
                .hasMessageContaining("backgroundColor");
        verify(repository, never()).upsert(any());
    }

    @Test
    void saveRejectsLogosWithForeignSchemes() {
        assertThatThrownBy(() -> service.save("inst-1", "app-1", "admin",
                new AppLoginBrandingDraft(null, "javascript:alert(1)",
                        null, null, null, null)))
                .isInstanceOf(ValidationException.class)
                .hasMessageContaining("logoUrl");
        verify(repository, never()).upsert(any());
    }

    @Test
    void saveRejectsCustomCssContainingScriptTags() {
        assertThatThrownBy(() -> service.save("inst-1", "app-1", "admin",
                new AppLoginBrandingDraft(null, null, null, null, null,
                        "body { color: red; } <SCRIPT>alert(1)</SCRIPT>")))
                .isInstanceOf(ValidationException.class)
                .hasMessageContaining("script tags");
        verify(repository, never()).upsert(any());
    }

    @Test
    void saveRejectsCustomCssBeyondTheLengthLimit() {
        String oversized = "a".repeat(AppLoginBrandingService.MAX_CUSTOM_CSS_LENGTH + 1);

        assertThatThrownBy(() -> service.save("inst-1", "app-1", "admin",
                new AppLoginBrandingDraft(null, null, null, null, null, oversized)))
                .isInstanceOf(ValidationException.class)
                .hasMessageContaining("exceeds");
        verify(repository, never()).upsert(any());
    }

    @Test
    void findForLoginDelegatesToTheAppIdLookup() {
        AppLoginBranding branding = new AppLoginBranding("app-1", "inst-1", "Portal",
                null, null, null, null, null, "admin", null);
        when(repository.findByAppId("app-1")).thenReturn(Optional.of(branding));

        assertThat(service.findForLogin("app-1")).contains(branding);
    }
}