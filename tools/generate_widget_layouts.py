#!/usr/bin/env python3
"""
Generuje XML layouty widgetu na ploche (app/src/main/res/layout/widget_*.xml).

RemoteViews nevedia meniť orientáciu LinearLayoutu za behu, preto má tablet (hodiny vľavo,
doplnky vpravo) vlastnú „_wide" variantu s rovnakými ID. Čas a teplotu jednoduchého dizajnu
kreslí aplikácia do bitmáp (launcher by font z aplikácie nahradil systémovým), v layoute sú
preto ImageView. Spustenie z koreňa repozitára:  python3 tools/generate_widget_layouts.py
"""
from pathlib import Path

RES = Path(__file__).resolve().parent.parent / "app/src/main/res/layout"
HEADER = '<?xml version="1.0" encoding="utf-8"?>\n<!-- Generované: tools/generate_widget_layouts.py – needitovať ručne. -->\n'
NS = 'xmlns:android="http://schemas.android.com/apk/res/android"'

def weather_anim(extra=""):
    """Animovaná ikona: HomeWidgetRenderer sem vloží nový ViewFlipper (widget_weather_flipper)
    so snímkami (widget_anim_frame), ktoré sa prelínajú; nový sa po pripojení sám rozbehne."""
    attrs = f"\n    {extra}" if extra else ""
    return f"""<FrameLayout
    android:id="@+id/weather_anim"
    android:layout_width="wrap_content"
    android:layout_height="wrap_content"{attrs}
    android:visibility="gone" />"""


def fun_anim():
    """Hodinové prekvapenie (animácia zo snímok): HomeWidgetRenderer sem pri každom prehraní
    vloží nový ViewFlipper (widget_fun_flipper) – nový pohľad sa po pripojení sám rozbehne
    (autoStart), kým existujúci by launcher iba prepoužil a nepreklápal by. Vrstva je navrchu
    cez celý widget a nie je klikateľná – ťuky prejdú na widget pod ňou."""
    return """
    <FrameLayout
        android:id="@+id/fun_anim"
        android:layout_width="match_parent"
        android:layout_height="match_parent"
        android:clickable="false"
        android:focusable="false"
        android:visibility="gone" />"""


def wrap_fun(inner):
    """Jednoduchý dizajn: koreň (LinearLayout widget_root) + vrstva s postavičkou vo FrameLayoute."""
    body = indent(inner.replace(f" {NS}", "").strip("\n"))
    return f"""{HEADER}<FrameLayout {NS}
    android:id="@+id/widget_frame"
    android:layout_width="match_parent"
    android:layout_height="match_parent">

{body}
{fun_anim()}
</FrameLayout>
"""


def simple(wide=False):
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


ANIM_FRAME = f"""{HEADER}<!-- Jeden snímok animovanej ikony počasia (dieťa ViewFlipperu weather_flipper). -->
<ImageView {NS}
    android:id="@+id/anim_frame"
    style="@style/WidgetImage" />
"""


WEATHER_FLIPPER = f"""{HEADER}<!-- Prehrávač animovanej ikony počasia: pri každom prekreslení nový (dieťa weather_anim). -->
<ViewFlipper {NS}
    android:id="@+id/weather_flipper"
    android:layout_width="wrap_content"
    android:layout_height="wrap_content"
    android:autoStart="true"
    android:inAnimation="@anim/widget_frame_in"
    android:outAnimation="@anim/widget_frame_out" />
"""


FUN_FLIPPER = f"""{HEADER}<!-- Prehrávač hodinového prekvapenia: pri každom prehraní nový (dieťa fun_anim), aby sa rozbehol. -->
<ViewFlipper {NS}
    android:id="@+id/fun_flipper"
    android:layout_width="match_parent"
    android:layout_height="match_parent"
    android:autoStart="true"
    android:clickable="false"
    android:focusable="false" />
"""


FUN_FRAME = f"""{HEADER}<!-- Jeden krok hodinového prekvapenia (dieťa ViewFlipperu fun_flipper); poloha = odsadenie rámu. -->
<FrameLayout {NS}
    android:id="@+id/fun_holder"
    android:layout_width="match_parent"
    android:layout_height="match_parent">

    <ImageView
        android:id="@+id/fun_sprite"
        style="@style/WidgetImage" />
</FrameLayout>
"""


def main():
    RES.mkdir(parents=True, exist_ok=True)
    for old in RES.glob("widget_simple_*.xml"):
        old.unlink()
    (RES / "widget_simple.xml").write_text(reindent(simple()), encoding="utf-8")
    (RES / "widget_simple_wide.xml").write_text(reindent(simple(wide=True)), encoding="utf-8")
    (RES / "widget_flip.xml").write_text(reindent(flip()), encoding="utf-8")
    (RES / "widget_flip_wide.xml").write_text(reindent(flip(wide=True)), encoding="utf-8")
    (RES / "widget_anim_frame.xml").write_text(reindent(ANIM_FRAME), encoding="utf-8")
    (RES / "widget_weather_flipper.xml").write_text(reindent(WEATHER_FLIPPER), encoding="utf-8")
    (RES / "widget_fun_flipper.xml").write_text(reindent(FUN_FLIPPER), encoding="utf-8")
    (RES / "widget_fun_frame.xml").write_text(reindent(FUN_FRAME), encoding="utf-8")
    print("ok:", sorted(p.name for p in RES.glob("widget_*.xml")))


if __name__ == "__main__":
    main()
