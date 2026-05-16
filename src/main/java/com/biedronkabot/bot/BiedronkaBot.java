package com.biedronkabot.bot;

import com.biedronkabot.ReportBuilder;
import com.biedronkabot.service.BiedronkaService;
import com.biedronkabot.service.WeatherService;
import org.telegram.telegrambots.bots.TelegramLongPollingBot;
import org.telegram.telegrambots.meta.api.methods.send.SendMessage;
import org.telegram.telegrambots.meta.api.objects.Update;
import org.telegram.telegrambots.meta.exceptions.TelegramApiException;

public class BiedronkaBot extends TelegramLongPollingBot {

    private static final int MAX_MSG_LEN = 4000;

    private final String botUsername;
    private final String defaultChatId;
    private final ReportBuilder reportBuilder;

    public BiedronkaBot(String botToken, String botUsername, String defaultChatId, String city) {
        super(botToken);
        this.botUsername   = botUsername;
        this.defaultChatId = defaultChatId;
        this.reportBuilder = new ReportBuilder(new BiedronkaService(), new WeatherService(city));
    }

    @Override
    public String getBotUsername() { return botUsername; }

    @Override
    public void onUpdateReceived(Update update) {
        if (!update.hasMessage() || !update.getMessage().hasText()) return;
        String text = update.getMessage().getText().trim();
        if ("/start".equals(text) || "/check".equals(text)) {
            sendDailyReport(update.getMessage().getChatId().toString());
        }
    }

    public void sendDailyReport() {
        sendDailyReport(defaultChatId);
    }

    public void sendDailyReport(String targetChatId) {
        sendLong(targetChatId, reportBuilder.build());
    }

    private void sendLong(String chatId, String text) {
        if (text.length() <= MAX_MSG_LEN) { sendHtml(chatId, text); return; }
        int split = text.lastIndexOf('\n', MAX_MSG_LEN);
        if (split < 0) split = MAX_MSG_LEN;
        sendHtml(chatId, text.substring(0, split));
        sendLong(chatId, text.substring(split).stripLeading());
    }

    private void sendHtml(String chatId, String text) {
        SendMessage msg = new SendMessage();
        msg.setChatId(chatId);
        msg.setText(text);
        msg.setParseMode("HTML");
        msg.disableWebPagePreview();
        try {
            execute(msg);
        } catch (TelegramApiException e) {
            System.err.println("Telegram send error: " + e.getMessage());
        }
    }
}
