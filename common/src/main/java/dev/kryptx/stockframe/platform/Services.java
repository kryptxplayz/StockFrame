package dev.kryptx.stockframe.platform;

import dev.kryptx.stockframe.platform.services.PlatformHelper;
import dev.kryptx.stockframe.platform.services.RegistrationHelper;
import java.util.ServiceLoader;

/**
 * The loader's side of StockFrame, for the code both loaders share. Each loader ships one implementation of each
 * service, named in its own META-INF/services files, and Java's ServiceLoader finds it (the MultiLoader Template's
 * pattern): shared code calls {@code Services.PLATFORM.isModLoaded(...)} and never names a loader class.
 */
public final class Services {

    public static final PlatformHelper PLATFORM = load(PlatformHelper.class);
    public static final RegistrationHelper REGISTRATION = load(RegistrationHelper.class);

    private Services() {}

    private static <T> T load(Class<T> service) {
        return ServiceLoader.load(service, Services.class.getClassLoader()).findFirst()
                .orElseThrow(() -> new IllegalStateException("No " + service.getName() + " for this loader"));
    }
}
