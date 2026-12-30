package com.quzhijie.server.features.passcodes;

import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;
import java.util.Locale;

public enum PasscodeScope {
    DIARY("日记"),
    HEALTH("健康档案"),
    TODO("待办事项"),
    STEAM("Steam 游戏库");

    private final String displayName;

    PasscodeScope(String displayName) {
        this.displayName = displayName;
    }

    public String apiPath() {
        return "/api/" + name().toLowerCase(Locale.ROOT);
    }

    public String cookieName() {
        return "blog_" + name().toLowerCase(Locale.ROOT) + "_access";
    }

    public String unlockPrompt() {
        return "请输入" + displayName + "口令";
    }

    public static PasscodeScope fromPath(String value) {
        try {
            return valueOf(value.toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException invalid) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "口令分类不存在");
        }
    }
}
