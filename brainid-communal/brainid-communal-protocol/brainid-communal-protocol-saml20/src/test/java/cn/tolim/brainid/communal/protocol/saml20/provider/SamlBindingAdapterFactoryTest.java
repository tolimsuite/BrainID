package cn.tolim.brainid.communal.protocol.saml20.provider;

import cn.tolim.brainid.communal.crypto.keystore.KeyStoreLoader;
import cn.tolim.brainid.communal.protocol.saml20.binding.BindingAdapter;
import cn.tolim.brainid.communal.protocol.saml20.extract.ExtractPostBindingAdapter;
import cn.tolim.brainid.communal.protocol.saml20.extract.ExtractRedirectBindingAdapter;
import cn.tolim.brainid.communal.protocol.saml20.extract.OpenHTTPPostDecoder;
import cn.tolim.brainid.communal.protocol.saml20.extract.OpenHTTPRedirectDecoder;
import org.junit.jupiter.api.Test;
import org.opensaml.common.binding.security.IssueInstantRule;
import org.opensaml.common.binding.security.MessageReplayRule;

import java.util.ArrayList;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Set;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;

class SamlBindingAdapterFactoryTest {

    @Test
    void createsIndependentRequestScopedAdaptersForConcurrentCallers() throws Exception {
        SamlBindingAdapterFactory factory = new SamlBindingAdapterFactory(
                mock(OpenHTTPPostDecoder.class),
                mock(OpenHTTPRedirectDecoder.class),
                mock(KeyStoreLoader.class),
                mock(IssueInstantRule.class),
                mock(MessageReplayRule.class),
                "brainid");
        int callers = 32;
        CountDownLatch ready = new CountDownLatch(callers);
        CountDownLatch start = new CountDownLatch(1);

        try (ExecutorService executor = Executors.newFixedThreadPool(callers)) {
            List<Future<ExtractRedirectBindingAdapter>> futures = new ArrayList<>();
            for (int index = 0; index < callers; index++) {
                futures.add(executor.submit(() -> {
                    ready.countDown();
                    start.await();
                    return factory.redirectExtractor();
                }));
            }

            try {
                assertThat(ready.await(5, TimeUnit.SECONDS)).isTrue();
            } finally {
                start.countDown();
            }

            Set<ExtractRedirectBindingAdapter> instances =
                    Collections.newSetFromMap(new IdentityHashMap<>());
            for (Future<ExtractRedirectBindingAdapter> future : futures) {
                instances.add(future.get(5, TimeUnit.SECONDS));
            }
            assertThat(instances).hasSize(callers);
        }
    }

    @Test
    void createsIndependentPostBindingAdapters() {
        SamlBindingAdapterFactory factory = new SamlBindingAdapterFactory(
                mock(OpenHTTPPostDecoder.class),
                mock(OpenHTTPRedirectDecoder.class),
                mock(KeyStoreLoader.class),
                mock(IssueInstantRule.class),
                mock(MessageReplayRule.class),
                "brainid");

        BindingAdapter first = factory.postBindingAdapter();
        BindingAdapter second = factory.postBindingAdapter();
        ExtractPostBindingAdapter firstExtractor = factory.postExtractor();
        ExtractPostBindingAdapter secondExtractor = factory.postExtractor();

        assertThat(first).isNotSameAs(second);
        assertThat(firstExtractor).isNotSameAs(secondExtractor);
    }
}
