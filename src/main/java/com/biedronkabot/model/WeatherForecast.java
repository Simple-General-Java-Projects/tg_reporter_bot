package com.biedronkabot.model;

public class WeatherForecast {
    private final String label;
    private final int tempMin;
    private final int tempMax;
    private final String description;
    private final double precipitationMm;
    private final double windSpeedMs;
    private final String emoji;

    public WeatherForecast(String label, int tempMin, int tempMax, String description,
                           double precipitationMm, double windSpeedMs, String emoji) {
        this.label           = label;
        this.tempMin         = tempMin;
        this.tempMax         = tempMax;
        this.description     = description;
        this.precipitationMm = precipitationMm;
        this.windSpeedMs     = windSpeedMs;
        this.emoji           = emoji;
    }

    public String getLabel()           { return label; }
    public int getTempMin()            { return tempMin; }
    public int getTempMax()            { return tempMax; }
    public String getDescription()     { return description; }
    public double getPrecipitationMm() { return precipitationMm; }
    public double getWindSpeedMs()     { return windSpeedMs; }
    public String getEmoji()           { return emoji; }
}
