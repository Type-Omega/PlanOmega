package com.typeomega.planomega.util;

import net.minecraft.client.resources.language.I18n;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.loading.FMLEnvironment;

/**
 * Safe localization helper that delegates to {@link I18n} in-game and falls back cleanly in headless unit tests.
 */
public final class Lang {

    private Lang() {}

    // EN: Avoid touching Minecraft's client-only I18n during headless JUnit runs where no resource manager exists.
    // PT: Evita acessar o I18n exclusivo do cliente durante testes JUnit headless onde não há gerenciador de recursos.
    // ZH: 在没有资源管理器的无头 JUnit 测试期间避免访问仅客户端的 I18n。
    private static final boolean IN_CLIENT = detectClient();

    private static boolean detectClient() {
        try {
            return FMLEnvironment.dist == Dist.CLIENT;
        } catch (Throwable ignored) {
            return false;
        }
    }

    public static String tr(final String key, final Object... args) {
        if (IN_CLIENT) {
            try {
                if (I18n.exists(key)) {
                    return I18n.get(key, args);
                }
            } catch (Throwable ignored) {
                // Fall through to headless fallback
            }
        }
        if (args == null || args.length == 0) {
            return key;
        }
        try {
            return String.format(key, args);
        } catch (Exception ignored) {
            return key;
        }
    }

    public static boolean exists(final String key) {
        if (IN_CLIENT) {
            try {
                return I18n.exists(key);
            } catch (Throwable ignored) {
                return false;
            }
        }
        return false;
    }
}
