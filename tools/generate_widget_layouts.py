#!/usr/bin/env python3
"""
Generuje XML layouty widgetu na ploche (app/src/main/res/layout/widget_*.xml).

RemoteViews nevedia meniť font za behu, preto má každý pribalený font vlastný layout
s rovnakými ID. Spustenie z koreňa repozitára:  python3 tools/generate_widget_layouts.py
"""
from pathlib import Path

RES = Path(__file__).resolve().parent.parent / "app/src/main/res/layout"
HEADER = '<?xml version="1.0" encoding="utf-8"?>\n<!-- Generované: tools/generate_widget_layouts.py – needitovať ručne. -->\n'
NS = 'xmlns:android="http://schemas.android.com/apk/res/android"'

FONTS = {
    "anton": 'android:fontFamily="@font/anton_regular"',
    "bebas": 'android:fontFamily="@font/bebas_neue_regular"',
    "league": 'android:fontFamily="@font/league_gothic"',
    "shoulders": 'android:fontFamily="@font/big_shoulders_black"',
    "condensed": 'android:fontFamily="sans-serif-condensed"\n            android:textStyle="bold"',
}


def clock(id_, font, fmt, extra=""):
    return f"""<TextClock
            android:id="@+id/{id_}"
            style="@style/WidgetClockText"
            {font}
            android:format12Hour="{fmt}"
            android:format24Hour="{fmt}"{extra} />"""


def simple(font):
    fc = "\n".join(
        f"""
        <LinearLayout
            android:id="@+id/forecast_{i}"
            android:layout_width="0dp"
            android:layout_height="wrap_content"
            android:layout_weight="1"
            android:gravity="{g}|center_vertical"
            android:orientation="horizontal">

            <ImageView
                android:id="@+id/forecast_{i}_icon"
                style="@style/WidgetImage" />

            <LinearLayout
                android:layout_width="wrap_content"
                android:layout_height="wrap_content"
                android:orientation="vertical">

                <TextView
                    android:id="@+id/forecast_{i}_day"
                    style="@style/WidgetShadowText"
                    android:textColor="#EEFFFFFF"
                    android:fontFamily="sans-serif-medium" />

                <TextView
                    android:id="@+id/forecast_{i}_temp"
                    style="@style/WidgetShadowText"
                    android:textColor="#FFFFFFFF" />
            </LinearLayout>
        </LinearLayout>"""
        for i, g in enumerate(["start", "center_horizontal", "end"])
    )
    return f"""{HEADER}<LinearLayout {NS}
    android:id="@+id/widget_root"
    android:layout_width="match_parent"
    android:layout_height="match_parent"
    android:gravity="center_vertical|start"
    android:orientation="vertical">

    <LinearLayout
        android:id="@+id/clock_row"
        android:layout_width="wrap_content"
        android:layout_height="wrap_content"
        android:baselineAligned="false"
        android:gravity="center_vertical"
        android:orientation="horizontal">

        {clock("clock_hours", font, "HH")}

        <TextView
            android:id="@+id/clock_separator"
            style="@style/WidgetClockText"
            {font}
            android:text=":"
            android:visibility="gone" />

        {clock("clock_minutes", font, "mm")}

        <TextClock
            android:id="@+id/clock_ampm"
            style="@style/WidgetShadowText"
            android:layout_gravity="bottom"
            android:format12Hour="a"
            android:format24Hour="a"
            android:visibility="gone" />

        <LinearLayout
            android:id="@+id/date_column"
            android:layout_width="wrap_content"
            android:layout_height="wrap_content"
            android:orientation="vertical"
            android:visibility="gone">

            {clock("clock_day", font, "EEEE", chr(10) + '            android:textAllCaps="true"')}

            {clock("clock_date", font, "d. M.")}
        </LinearLayout>
    </LinearLayout>

    <LinearLayout
        android:id="@+id/weather_row"
        android:layout_width="wrap_content"
        android:layout_height="wrap_content"
        android:gravity="center_vertical"
        android:orientation="horizontal">

        <ImageView
            android:id="@+id/weather_icon"
            style="@style/WidgetImage" />

        <LinearLayout
            android:layout_width="wrap_content"
            android:layout_height="wrap_content"
            android:orientation="vertical">

            <TextView
                android:id="@+id/weather_temp"
                style="@style/WidgetClockText"
                {font} />

            <TextView
                android:id="@+id/weather_label"
                style="@style/WidgetShadowText"
                android:layout_marginTop="4dp"
                android:fontFamily="sans-serif-medium" />
        </LinearLayout>
    </LinearLayout>

    <LinearLayout
        android:id="@+id/forecast_row"
        android:layout_width="match_parent"
        android:layout_height="wrap_content"
        android:orientation="horizontal"
        android:paddingStart="4dp"
        android:paddingEnd="4dp">
{fc}
    </LinearLayout>
{details_row()}
</LinearLayout>
"""


def details_row(color='#EEFFFFFF'):
    cols = "\n".join(
        f"""
        <TextView
            android:id="@+id/{id_}"
            style="@style/WidgetShadowText"
            android:layout_width="0dp"
            android:layout_weight="1"
            android:gravity="{g}"
            android:textColor="{color}" />"""
        for id_, g in [("detail_feels", "start"), ("detail_wind", "center_horizontal"), ("detail_humidity", "end")]
    )
    return f"""
    <LinearLayout
        android:id="@+id/details_row"
        android:layout_width="match_parent"
        android:layout_height="wrap_content"
        android:orientation="horizontal"
        android:visibility="gone">
{cols}
    </LinearLayout>"""


def card(name):
    return f"""
            <FrameLayout
                android:id="@+id/card_{name}"
                android:layout_width="wrap_content"
                android:layout_height="wrap_content">

                <ImageView
                    android:id="@+id/card_{name}_face"
                    style="@style/WidgetImage" />

                <TextClock
                    android:id="@+id/clock_{name}"
                    style="@style/WidgetFlipDigits"
                    android:format12Hour="{'HH' if name == 'hours' else 'mm'}"
                    android:format24Hour="{'HH' if name == 'hours' else 'mm'}" />
{'''
                <TextClock
                    android:id="@+id/clock_ampm"
                    style="@style/WidgetFlipDigits"
                    android:layout_gravity="bottom|start"
                    android:format12Hour="a"
                    android:format24Hour="a"
                    android:visibility="gone" />
''' if name == 'hours' else ''}
                <ImageView
                    android:id="@+id/card_{name}_overlay"
                    style="@style/WidgetImage" />
            </FrameLayout>"""


def indent(block, spaces=4):
    return "\n".join((" " * spaces + line) if line.strip() else "" for line in block.split("\n"))


def flip():
    fc = "\n".join(
        f"""
                <LinearLayout
                    android:id="@+id/forecast_{i}"
                    android:layout_width="0dp"
                    android:layout_height="match_parent"
                    android:layout_weight="1"
                    android:gravity="center"
                    android:orientation="horizontal">

                    <ImageView
                        android:id="@+id/forecast_{i}_icon"
                        style="@style/WidgetImage" />

                    <LinearLayout
                        android:layout_width="wrap_content"
                        android:layout_height="wrap_content"
                        android:orientation="vertical">

                        <TextView
                            android:id="@+id/forecast_{i}_day"
                            style="@style/WidgetShadowText"
                            android:fontFamily="sans-serif-medium" />

                        <TextView
                            android:id="@+id/forecast_{i}_temp"
                            style="@style/WidgetShadowText"
                            android:fontFamily="sans-serif-condensed"
                            android:textStyle="bold" />
                    </LinearLayout>
                </LinearLayout>"""
        for i in range(3)
    )
    return f"""{HEADER}<FrameLayout {NS}
    android:id="@+id/widget_root"
    android:layout_width="match_parent"
    android:layout_height="match_parent">

    <LinearLayout
        android:layout_width="match_parent"
        android:layout_height="wrap_content"
        android:layout_gravity="center_vertical"
        android:orientation="vertical">

        <FrameLayout
            android:id="@+id/glass"
            android:layout_width="match_parent"
            android:layout_height="wrap_content">

            <ImageView
                android:id="@+id/glass_bg"
                style="@style/WidgetImage" />

            <LinearLayout
                android:id="@+id/cards_row"
                android:layout_width="wrap_content"
                android:layout_height="wrap_content"
                android:layout_gravity="top|center_horizontal"
                android:orientation="horizontal">
{indent(card("hours"))}

                <TextView
                    android:id="@+id/cards_gap"
                    android:layout_width="wrap_content"
                    android:layout_height="1dp" />
{indent(card("minutes"))}
            </LinearLayout>

            <ImageView
                android:id="@+id/weather_icon"
                style="@style/WidgetImage"
                android:layout_gravity="top|center_horizontal" />

            <LinearLayout
                android:id="@+id/info_left"
                android:layout_width="wrap_content"
                android:layout_height="wrap_content"
                android:layout_gravity="top|start"
                android:orientation="vertical">

                <TextView
                    android:id="@+id/weather_city"
                    style="@style/WidgetShadowText"
                    android:fontFamily="sans-serif-medium" />

                <TextView
                    android:id="@+id/weather_condition"
                    style="@style/WidgetShadowText"
                    android:fontFamily="sans-serif-medium"
                    android:textStyle="bold" />
            </LinearLayout>

            <LinearLayout
                android:id="@+id/info_right"
                android:layout_width="wrap_content"
                android:layout_height="wrap_content"
                android:layout_gravity="top|end"
                android:gravity="end"
                android:orientation="vertical">

                <TextClock
                    android:id="@+id/clock_date"
                    style="@style/WidgetShadowText"
                    android:format12Hour="d. MMMM"
                    android:format24Hour="d. MMMM" />

                <TextClock
                    android:id="@+id/clock_day"
                    style="@style/WidgetShadowText"
                    android:format12Hour="EEEE"
                    android:format24Hour="EEEE" />

                <TextView
                    android:id="@+id/weather_temp"
                    style="@style/WidgetShadowText"
                    android:fontFamily="sans-serif-condensed"
                    android:includeFontPadding="false"
                    android:textStyle="bold" />
            </LinearLayout>
{indent(details_row(), 8)}
        </FrameLayout>

        <FrameLayout
            android:id="@+id/dock"
            android:layout_width="match_parent"
            android:layout_height="wrap_content"
            android:visibility="gone">

            <ImageView
                android:id="@+id/dock_bg"
                style="@style/WidgetImage" />

            <LinearLayout
                android:layout_width="match_parent"
                android:layout_height="match_parent"
                android:orientation="horizontal">
{fc}
            </LinearLayout>
        </FrameLayout>
    </LinearLayout>
</FrameLayout>
"""


def main():
    RES.mkdir(parents=True, exist_ok=True)
    for name, font in FONTS.items():
        (RES / f"widget_simple_{name}.xml").write_text(simple(font), encoding="utf-8")
    (RES / "widget_flip.xml").write_text(flip(), encoding="utf-8")
    print("ok:", sorted(p.name for p in RES.glob("widget_*.xml")))


if __name__ == "__main__":
    main()
