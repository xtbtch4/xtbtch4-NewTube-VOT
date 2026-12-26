package com.newtube.mobile.ui.settings;

import android.content.Context;
import android.text.InputType;
import android.view.View;
import android.widget.EditText;
import android.widget.LinearLayout;

import androidx.annotation.NonNull;

import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.newtube.mobile.yavot.YandexVotConfig;

import java.util.ArrayList;
import java.util.List;

/** Phone settings for Yandex voice-over translation. */
final class YandexVotSettingsPage {
    private static final String[] LANGUAGES = {"ru", "uk", "en", "tr", "de", "fr", "es", "it", "pl"};
    private static final String[] LABELS = {"Русский", "Українська", "English", "Türkçe", "Deutsch", "Français", "Español", "Italiano", "Polski"};

    private YandexVotSettingsPage() { }

    static CharSequence summary(Context context) {
        boolean token = YandexVotConfig.hasOAuthToken(context);
        String language = YandexVotConfig.getTargetLanguage(context);
        return (YandexVotConfig.isEnabled(context) ? "Включён" : "Выключен")
                + " · " + language.toUpperCase(java.util.Locale.ROOT)
                + (token ? " · токен задан" : " · нужен OAuth-токен");
    }

    @NonNull
    static SettingsPages.Page build(Context context) {
        List<SettingsRow> rows = new ArrayList<>();
        rows.add(SettingsRow.note("Перевод озвучки через Yandex VOT. OAuth-токен хранится только в приватных настройках приложения."));
        rows.add(SettingsRow.toggle("Включить перевод", "Разрешить использование YaVoT во время воспроизведения.",
                () -> YandexVotConfig.isEnabled(context), enabled -> YandexVotConfig.setEnabled(context, enabled))
                .enabledWhen(() -> YandexVotConfig.hasOAuthToken(context)));
        rows.add(SettingsRow.action(0, "OAuth-токен", () -> YandexVotConfig.hasOAuthToken(context)
                        ? "Сохранён · нажмите, чтобы изменить" : "Не задан · нажмите, чтобы добавить",
                page -> editToken(page, context)));
        SettingsRow.Choice<String> language = SettingsRow.choice("Язык перевода");
        for (int i = 0; i < LANGUAGES.length; i++) {
            language.option(LABELS[i], LANGUAGES[i]);
        }
        rows.add(language.bind(() -> YandexVotConfig.getTargetLanguage(context),
                value -> YandexVotConfig.setTargetLanguage(context, value)));
        rows.add(SettingsRow.note("После сохранения токена перевод можно будет включить. Само подключение сетевого запроса и подмены аудиодорожки к плееру ещё требует отдельной реализации."));
        return new SettingsPages.Page("Яндекс VOT", rows);
    }

    private static void editToken(SettingsPageFragment page, Context context) {
        EditText input = new EditText(context);
        input.setSingleLine(true);
        input.setHint("OAuth-токен Yandex");
        input.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);
        input.setText(YandexVotConfig.getOAuthToken(context));
        input.setSelection(input.length());
        int padding = (int) (20 * context.getResources().getDisplayMetrics().density);
        LinearLayout container = new LinearLayout(context);
        container.setOrientation(LinearLayout.VERTICAL);
        container.setPadding(padding, padding / 2, padding, 0);
        container.addView(input, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT));
        page.showDialog(new MaterialAlertDialogBuilder(context)
                .setTitle("OAuth-токен Yandex")
                .setMessage("Вставьте токен. Он останется на этом устройстве и не будет встроен в APK.")
                .setView(container)
                .setPositiveButton("Сохранить", (dialog, which) -> {
                    YandexVotConfig.setOAuthToken(context, input.getText().toString());
                    page.rebuild();
                })
                .setNeutralButton("Удалить", (dialog, which) -> {
                    YandexVotConfig.setOAuthToken(context, "");
                    YandexVotConfig.setEnabled(context, false);
                    page.rebuild();
                })
                .setNegativeButton(android.R.string.cancel, null)
                .create());
    }
}
