#!/usr/bin/env python3
"""
Generuje XML layouty widgetu na ploche (app/src/main/res/layout/widget_*.xml).

RemoteViews nevedia meniť orientáciu LinearLayoutu za behu, preto má tablet (hodiny vľavo,
doplnky vpravo) vlastnú „_wide" variantu s rovnakými ID. Čas a teplotu jednoduchého dizajnu
kreslí aplikácia do bitmáp (launcher by font z aplikácie nahradil systémovým), v layoute sú
preto ImageView. Spustenie z koreňa repozitára:  python3 tools/generate_widget_layouts.py
"""
import re
from pathlib import Path

RES = Path(__file__).resolve().parent.parent / "app/src/main/res/layout"
HEADER = '<?xml version="1.0" encoding="utf-8"?>\n<!-- Generované: tools/generate_widget_layouts.py – needitovať ručne. -->\n'
NS = 'xmlns:android="http://schemas.android.com/apk/res/android"'

# Počet snímok animovanej ikony (= HomeAnimation.FRAMES). Snímky sú pevné ImageView v layoute,
# nie vnorené RemoteViews: launcher HyperOS pri každej čiastočnej aktualizácii znova použije
# celý widget a bitmapy vnorených snímok sa pri tom strácali (ikona v slučke mizla).
ANIM_FRAMES = 36


def weather_anim(extra=""):
    """Animovaná ikona: pevné snímky anim_0…anim_N, bitmapy nastavuje HomeWidgetRenderer.
    Bez prelínania: dva prekryté polopriehľadné snímky (mraky) by na chvíľu zhustli a ikona
    by blikala. Nečinný interval je 1 s (nie „nikdy"): ViewFlipper si nový interval prečíta
    až pri ďalšom preklopení, takže by sa po prepoužití pohľadov inak nikdy nerozbehol."""
    attrs = f"\n    {extra}" if extra else ""
    frames = "\n".join(
        f"""
    <ImageView
        android:id="@+id/anim_{i}"
        style="@style/WidgetImage" />""" for i in range(ANIM_FRAMES)
    )
    return f"""<ViewFlipper
    android:id="@+id/weather_anim"
    android:layout_width="wrap_content"
    android:layout_height="wrap_content"{attrs}
    android:autoStart="true"
    android:flipInterval="1000"
    android:measureAllChildren="true"
    android:visibility="gone">
{frames}
</ViewFlipper>"""


IDS_KT = Path(__file__).resolve().parent.parent / "app/src/main/java/sk/bucala/flipweather/homewidget/AnimFrameIds.kt"


def anim_ids_kotlin():
    ids = ",\n".join(f"    R.id.anim_{i}" for i in range(ANIM_FRAMES))
    return f"""// Generované: tools/generate_widget_layouts.py – needitovať ručne.
package sk.bucala.flipweather.homewidget

import sk.bucala.flipweather.R

/** ID pevných snímok animovanej ikony počasia (deti ViewFlipperu weather_anim). */
internal val ANIM_FRAME_IDS = intArrayOf(
{ids},
)
"""


def fun_anim():
    """Hodinové prekvapenie (animácia zo snímok): snímky pridáva HomeWidgetRenderer, vrstva je
    navrchu cez celý widget a nie je klikateľná – ťuky prejdú na widget pod ňou."""
    return """
    <ViewFlipper
        android:id="@+id/fun_anim"
        android:layout_width="match_parent"
        android:layout_height="match_parent"
        android:autoStart="true"
        android:clickable="false"
        android:focusable="false"
        android:flipInterval="1000"
        android:visibility="gone" />

    <!-- Živé snímky GIF-u: jednoduchý dizajn ich dostáva čiastočnými aktualizáciami z aplikácie
         (nezávisí od toho, či launcher rozbehne ViewFlipper). Poloha = odsadenie rámu. -->
    <FrameLayout
        android:id="@+id/fun_live_holder"
        android:layout_width="match_parent"
        android:layout_height="match_parent"
        android:clickable="false"
        android:focusable="false"
        android:visibility="gone">

        <ImageView
            android:id="@+id/fun_live"
            style="@style/WidgetImage" />
    </FrameLayout>"""


def no_clip(xml):
    """Bez orezávania: bitmapy času a teploty majú okraje (tieň, oblé spodky číslic) vtiahnuté
    zápornými okrajmi do rámca – s predvoleným clipChildren by ich rodičia odrezali na účiari."""
    return re.sub(
        r"<(LinearLayout|FrameLayout)\n(\s+)",
        lambda m: f'<{m.group(1)}\n{m.group(2)}android:clipChildren="false"\n{m.group(2)}android:clipToPadding="false"\n{m.group(2)}',
        xml,
    )


def wrap_fun(inner):
    """Jednoduchý dizajn: koreň (LinearLayout widget_root) + vrstva s postavičkou vo FrameLayoute."""
    body = no_clip(indent(inner.replace(f" {NS}", "").strip("\n")))
    return f"""{HEADER}<FrameLayout {NS}
    android:id="@+id/widget_frame"
    android:clipChildren="false"
    android:clipToPadding="false"
    android:layout_width="match_parent"
    android:layout_height="match_parent">

    <!-- Voliteľná doska (sklo) pod jednoduchým štýlom; bitmapu kreslí HomeWidgetRenderer. -->
    <ImageView
        android:id="@+id/simple_panel"
        style="@style/WidgetImage"
        android:layout_gravity="center"
        android:visibility="gone" />

{body}
{fun_anim()}
</FrameLayout>
"""


def simple(wide=False):
    # Široký (tablet): úzky stĺpec vedľa hodín → ikona predpovede nad textom, všetko na stred.
    fc_orientation = "vertical" if wide else "horizontal"
    fc_text_gravity = '\n                android:gravity="center_horizontal"' if wide else ""
    fc = "\n".join(
        f"""
        <LinearLayout
            android:id="@+id/forecast_{i}"
            android:layout_width="0dp"
            android:layout_height="wrap_content"
            android:layout_weight="1"
            android:gravity="{g}|center_vertical"
            android:orientation="{fc_orientation}">

            <ImageView
                android:id="@+id/forecast_{i}_icon"
                style="@style/WidgetImage" />

            <LinearLayout
                android:layout_width="wrap_content"
                android:layout_height="wrap_content"{fc_text_gravity}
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
        for i, g in enumerate(["center_horizontal"] * 3 if wide else ["start", "center_horizontal", "end"])
    )
    clock_block = """
    <LinearLayout
        android:id="@+id/clock_block"
        android:layout_width="wrap_content"
        android:layout_height="wrap_content"
        android:gravity="start"
        android:orientation="vertical">

        <!-- Čas (hodiny, minúty, AM/PM, deň a dátum) ako jedna bitmapa vo zvolenom fonte. -->
        <FrameLayout
            android:id="@+id/clock_frame"
            android:layout_width="wrap_content"
            android:layout_height="wrap_content">

            <ImageView
                android:id="@+id/clock_image"
                style="@style/WidgetImage" />

            <!-- Dvojbodka; pri animáciách na ploche bliká (launcher ju zastaví pri zhasnutom displeji). -->
            <ViewFlipper
                android:id="@+id/clock_separator_blink"
                android:layout_width="wrap_content"
                android:layout_height="wrap_content"
                android:autoStart="true"
                android:flipInterval="2147483647"
                android:visibility="gone">

                <ImageView
                    android:id="@+id/clock_separator"
                    style="@style/WidgetImage" />

                <ImageView
                    android:id="@+id/clock_separator_off"
                    style="@style/WidgetImage"
                    android:alpha="0" />
            </ViewFlipper>
        </FrameLayout>
    </LinearLayout>"""

    extras = f"""
    <LinearLayout
        android:id="@+id/weather_row"
        android:layout_width="wrap_content"
        android:layout_height="wrap_content"
        android:gravity="center_vertical"
        android:orientation="horizontal">

        <ImageView
            android:id="@+id/weather_icon"
            style="@style/WidgetImage" />

        {weather_anim()}

        <LinearLayout
            android:layout_width="wrap_content"
            android:layout_height="wrap_content"
            android:orientation="vertical">

            <ImageView
                android:id="@+id/weather_temp"
                style="@style/WidgetImage" />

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
{details_row()}"""

    if not wide:
        return wrap_fun(f"""<LinearLayout {NS}
    android:id="@+id/widget_root"
    android:layout_width="match_parent"
    android:layout_height="match_parent"
    android:gravity="center_vertical|start"
    android:orientation="vertical">
{clock_block}
{extras}
</LinearLayout>
""")
    # Tablet: hodiny vľavo, doplnky v stĺpci vpravo.
    return wrap_fun(f"""<LinearLayout {NS}
    android:id="@+id/widget_root"
    android:layout_width="match_parent"
    android:layout_height="match_parent"
    android:baselineAligned="false"
    android:gravity="center_vertical|start"
    android:orientation="horizontal">
{clock_block}

    <LinearLayout
        android:id="@+id/extras_column"
        android:layout_width="0dp"
        android:layout_height="wrap_content"
        android:layout_weight="1"
        android:gravity="start"
        android:orientation="vertical">
{indent(extras)}
    </LinearLayout>
</LinearLayout>
""")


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


def reindent(xml):
    """Jednotné odsadenie (4 medzery na úroveň, atribúty o úroveň hlbšie) bez ohľadu na šablóny."""
    out, depth, in_tag = [], 0, False
    for raw in xml.split("\n"):
        line = raw.strip()
        if not line:
            out.append("")
            continue
        if line.startswith("<?") or line.startswith("<!--"):
            out.append("    " * depth + line)
            continue
        if line.startswith("</"):
            depth -= 1
            out.append("    " * depth + line)
            continue
        if line.startswith("<"):
            out.append("    " * depth + line)
            in_tag = True
        else:
            out.append("    " * (depth + 1) + line)
        if in_tag and line.endswith("/>"):
            in_tag = False
        elif in_tag and line.endswith(">"):
            in_tag = False
            depth += 1
    assert depth == 0, "neuzavretý element"
    return "\n".join(out).rstrip() + "\n"


def indent(block, spaces=4):
    return "\n".join((" " * spaces + line) if line.strip() else "" for line in block.split("\n"))


def flip(wide=False):
    fc = "\n".join(
        f"""
                <LinearLayout
                    android:id="@+id/forecast_{i}"
                    android:layout_width="{'match_parent' if wide else '0dp'}"
                    android:layout_height="{'0dp' if wide else 'match_parent'}"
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
        android:layout_width="{'wrap_content' if wide else 'match_parent'}"
        android:layout_height="wrap_content"
        android:layout_gravity="{'center' if wide else 'center_vertical'}"
        android:baselineAligned="false"
        android:orientation="{'horizontal' if wide else 'vertical'}">

        <FrameLayout
            android:id="@+id/glass"
            android:layout_width="{'wrap_content' if wide else 'match_parent'}"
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

            {weather_anim('android:layout_gravity="top|center_horizontal"')}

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
            android:layout_width="{'wrap_content' if wide else 'match_parent'}"
            android:layout_height="wrap_content"
            android:visibility="gone">

            <ImageView
                android:id="@+id/dock_bg"
                style="@style/WidgetImage" />

            <LinearLayout
                android:id="@+id/dock_items"
                android:layout_width="match_parent"
                android:layout_height="match_parent"
                android:orientation="{'vertical' if wide else 'horizontal'}">
{fc}
            </LinearLayout>
        </FrameLayout>
    </LinearLayout>
{fun_anim()}
</FrameLayout>
"""


FUN_FRAME = f"""{HEADER}<!-- Jeden krok hodinového prekvapenia (dieťa ViewFlipperu fun_anim); poloha = odsadenie rámu. -->
<FrameLayout {NS}
    android:id="@+id/fun_holder"
    android:layout_width="match_parent"
    android:layout_height="match_parent">

    <ImageView
        android:id="@+id/fun_sprite"
        style="@style/WidgetImage" />
</FrameLayout>
"""


def dark(xml):
    """Tmavá varianta: texty takmer čierne so svetlým „halo" (farby nastaví aj HomeWidgetRenderer)."""
    out = xml.replace('style="@style/WidgetShadowText"', 'style="@style/WidgetShadowTextDark"')
    out = out.replace('android:textColor="#EEFFFFFF"', 'android:textColor="#E61B1E23"')
    return out.replace('android:textColor="#FFFFFFFF"', 'android:textColor="#FF1B1E23"')


def main():
    RES.mkdir(parents=True, exist_ok=True)
    for old in [*RES.glob("widget_simple_*.xml"), *RES.glob("widget_flip_*.xml")]:
        old.unlink()
    # Každé rozloženie dvakrát (…_alt je identická kópia): HomeWidgets ich pri plnom
    # prekreslení strieda, aby launcher widget vytvoril nanovo namiesto prepoužitia pohľadov –
    # iba tak sa animácie (ViewFlipper, GIF) na všetkých launcheroch spoľahlivo rozbehnú.
    for name, body in (
        ("widget_simple", simple()),
        ("widget_simple_wide", simple(wide=True)),
        ("widget_flip", flip()),
        ("widget_flip_wide", flip(wide=True)),
    ):
        # …_dark: tmavé texty so svetlým tieňom na svetlej tapete (RemoteViews tieň meniť nevedia).
        for suffix, text in (("", reindent(body)), ("_dark", dark(reindent(body)))):
            (RES / f"{name}{suffix}.xml").write_text(text, encoding="utf-8")
            (RES / f"{name}{suffix}_alt.xml").write_text(text, encoding="utf-8")
    old_frame = RES / "widget_anim_frame.xml"
    if old_frame.exists():
        old_frame.unlink()
    IDS_KT.write_text(anim_ids_kotlin(), encoding="utf-8")
    (RES / "widget_fun_frame.xml").write_text(reindent(FUN_FRAME), encoding="utf-8")
    print("ok:", sorted(p.name for p in RES.glob("widget_*.xml")))


if __name__ == "__main__":
    main()
