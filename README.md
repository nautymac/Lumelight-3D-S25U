<p align="center">
  <img src="app/src/main/res/mipmap-xxxhdpi/ic_launcher.png" width="128" alt="Lumelight 3D S25U">
</p>

<h1 align="center">Lumelight 3D — S25 Ultra</h1>

<p align="center">
  Moonlight-based glasses-free 3D game streaming for the Galaxy S25 Ultra with a SpatialGlass 3D film<br>
  갤럭시 S25 Ultra + SpatialGlass 3D 필름용 무안경 3D 게임 스트리밍
</p>

<p align="center">
  <a href="#한국어">한국어</a> · <a href="#english">English</a>
</p>

---

## 한국어

[Artemis](https://github.com/ClassicOldSong/moonlight-android)(Moonlight Android 포크)를 바탕으로 한 [Lumelight 3D](https://github.com/nautymac/Lumelight-3D)의 **갤럭시 S25 Ultra + SpatialGlass 3D 필름** 버전입니다. PC 게임을 스트리밍하면서 폰에서 안경 없이 3D로 봅니다.

Leia 태블릿과 달리 이 필름은 **렌즈일 뿐**이라 기기에 3D 엔진이 없습니다. 그래서 이 앱이 직접 합니다.

- **위빙**: 두 눈 그림을 화소마다 필름의 렌즈에 맞춰 섞습니다. 색(빨강·초록·파랑)마다 따로 측정한 섞기 곡선을 씁니다.
- **눈 추적**: 앞카메라로 두 눈의 홍채를 초당 약 60번 찾아, 눈과의 거리와 두 눈을 잇는 선의 기울기에 맞춰 위빙을 맞춥니다(v20.2.8부터 위빙은 머리 위치를 따라 움직이지 않습니다). 기기 안에서만 처리하고 영상은 어디에도 보내지 않습니다.

### v20.2.9에서 바뀐 것

- **3D 조절 바 나눔 (DepthFlix S25U와 같은 배치)**: 오른쪽 위 버튼이 **자동 › · 밝기 · 3D 조절**이 되었습니다. **3D 조절**은 **위상**만, 새 **밝기** 버튼은 **밝기·대비**만 엽니다. 자주 쓰는 위상만 바로 나옵니다. 누른 버튼을 다시 누르면 닫힙니다.
- **위상 막대가 0.99 → 1에서 튀지 않음**: 위상 막대가 열릴 때 지금 값이 **가운데**에 오고 양쪽으로 반 바퀴씩 움직입니다. 0.99에서 **+**를 눌러도 막대가 처음으로 돌아가지 않고 1.00, 1.01로 이어집니다(위상은 한 바퀴 돌면 같은 값이라 그림도 그대로 이어집니다).

### v20.2.8에서 바뀐 것

- **자동 기울기 (새 기능)**: 폰을 핸들처럼 2~3°만 돌리거나 고개를 기울여도 3D가 깨지던 것을 줄였습니다. 앞카메라가 두 눈을 잇는 선의 기울기를 읽어 위상을 저절로 옮깁니다. **처음부터 켜져 있습니다.** 3D 중 오른쪽 위 **3D 조절** 왼쪽의 **자동 ›**를 누르면 **자동 기울기 켬/끔** 버튼이 나오고, 다시 누르면 숨겨집니다.
- **위빙 고정**: 위빙이 머리의 좌우·위아래 위치를 따라 움직이지 않습니다. 이쪽이 더 안정적이었습니다. 그래서 3D 조절 바의 **추적** 줄이 빠졌습니다.
- **거리 보정**: 눈과의 거리에 따라 렌즈 줄 간격이 달라 보이는 것을 맞춥니다(DepthFlix S25U v1.4.2와 같은 값).

### 기능

| 기능 | 설명 |
|---|---|
| **PC가 보내는 SBS 그대로 3D** | 3D Source = *좌우 분할 (PC가 3D로 보냄)*. Geo-11, 3D Vision, SBS 영상 등을 필름에 맞춰 섞습니다. |
| **2D 게임을 3D로** | 3D Source = *2D → 3D (AI)*. 폰의 깊이 모델로 3D를 만듭니다. |
| **세 손가락 1초** | 언제든 SBS 그대로 ↔ 필름 3D 전환. 터치 설정과 상관없이 동작합니다. |
| **3D 조절 바** | 3D 중 오른쪽 위 **3D 조절** 버튼 → 위상, **밝기** 버튼 → 밝기·대비를 보면서 맞춥니다. 값은 저장됩니다. 왼쪽의 **자동 ›**로 **자동 기울기 켬/끔**을 보이거나 숨깁니다. 값을 바꾸면 1.5초 뒤에, 그냥 열어 두기만 하면 5초 뒤에 스스로 닫힙니다. |
| **밝기·대비 보정** | 필름 3D는 각 눈에 화소 일부만 가서 어둡습니다. 기본으로 밝기 1.4, 대비 1.15로 올립니다(조절 가능). |
| **16:9 정중앙** | 1080p 등 어떤 해상도도 화면 정중앙에 같은 여백으로 놓고, 화소를 늘리지 않아 위빙이 정확합니다. |

### 설치

1. [Releases](../../releases)에서 `Lumelight3D-S25Ultra-*.apk`를 받아 설치합니다.
2. 처음 3D를 켤 때 **카메라 권한**을 허용합니다(눈 추적용).
3. 설정 › 3D 출력 = **무안경 3D (SpatialGlass 필름)**, 3D 소스는 PC가 보내는 화면에 맞게 고릅니다.

기존 Lumelight·Moonlight와 패키지가 달라(`com.limelight.glass.noirdebug`) 함께 설치할 수 있습니다.

### 잘 보는 법

- **거리 30~40 cm**에서 보세요. 20 cm처럼 너무 가까우면 두 눈에 같은 그림이 들어가 2D가 됩니다.
- **앞카메라가 왼쪽**에 오게 가로로 듭니다. 3D를 켜면 이 방향으로 고정됩니다(반대 방향이면 색이 갈라져 보입니다).
- 3D가 겹치거나 뒤집혀 보이면 **3D 조절 › 위상**을 천천히 움직여 가장 선명한 곳에 둡니다. 폰이나 고개를 기울일 때 깨지면 **자동 ›**에서 **자동 기울기**가 켜져 있는지 봅니다.

### 빌드

`nonRoot_gameGlass` 플레이버입니다(`src/glass/`). Leia 바이너리는 필요 없습니다.

```
gradlew :app:assembleNonRoot_gameGlassDebug
```

필름 렌즈 값(간격 1.51207, 기울기 −0.19057)은 S25 Ultra(SM-S938N)에서 측정한 값이며 `GlassSettings`에 들어 있습니다. 다른 폰·필름에서는 맞지 않을 수 있습니다.

Leia 태블릿용 원래 설명은 [docs/README.leia.md](docs/README.leia.md)에 있습니다.

---

## English

The **Galaxy S25 Ultra + SpatialGlass 3D film** edition of [Lumelight 3D](https://github.com/nautymac/Lumelight-3D), built on [Artemis](https://github.com/ClassicOldSong/moonlight-android) (a Moonlight Android fork). Stream PC games and see them in 3D on the phone, no glasses.

Unlike the Leia tablets, the film is **only a lens**: the phone has no 3D engine of its own. So the app does it itself:

- **Weaving**: both eyes' pictures are mixed per pixel to match the film's lenses, with blending curves measured separately for red, green and blue.
- **Eye tracking**: the front camera finds both irises about 60 times a second and sets the weave for how far your eyes are and how the line between them is tilted (since v20.2.8 the weave no longer moves with your head's position). Everything stays on the phone; no video leaves it.

### What's new in v20.2.9

- **The 3D tune bar split (the same layout as DepthFlix S25U)**: the top-right buttons are now **Auto › · Bright · 3D tune**. **3D tune** opens the **phase** alone, and the new **Bright** button opens **brightness and contrast**. Tap the same button again to close it.
- **The phase slider no longer jumps at 0.99 → 1**: it opens **centred** on the current value and goes half a turn each way. Pressing **+** at 0.99 carries on to 1.00, 1.01 instead of jumping back to the start (the phase goes round, so the picture carries on too).

### What's new in v20.2.8

- **Auto tilt (new)**: 3D used to break when the phone turned 2–3° like a steering wheel, or the head tilted. The front camera now reads the tilt of the line between your eyes and moves the phase by itself. **It is on from the start.** In 3D, tap **Auto ›** left of **3D tune** at the top right to show the **Auto tilt on/off** button; tap it again to hide it.
- **Fixed weave**: the weave no longer moves with your head's position (sideways or up and down); 3D held steadier this way. So the **Track** row is gone from the 3D tune bar.
- **Distance correction**: the lens stripes look closer or wider apart with your distance; this is now corrected (the same value as DepthFlix S25U v1.4.2).

### Features

| Feature | What it does |
|---|---|
| **3D from the PC's side-by-side** | 3D Source = *Side by Side (host sends 3D)*. Geo-11, 3D Vision, SBS videos and the like are woven for the film. |
| **2D games in 3D** | 3D Source = *2D to 3D (AI)*. The phone's depth model makes the 3D. |
| **Three-finger hold (1 s)** | Switches between plain side-by-side and film 3D at any time, whatever the touch settings. |
| **3D tune bar** | While in 3D, tap **3D tune** (top right) to adjust the phase, or **Bright** for brightness and contrast, while watching. Values are saved. **Auto ›** on its left shows or hides **Auto tilt on/off**. The bar closes by itself 1.5 s after a change, or after 5 s if you just leave it open. |
| **Brightness and contrast lift** | Film 3D is dimmer because each eye gets only part of the pixels. The picture is lifted by default (brightness 1.4, contrast 1.15), adjustable. |
| **16:9 dead centre** | Any resolution (1080p included) sits in the exact centre with equal bars, and pixels are never stretched, so the weave stays exact. |

### Install

1. Download `Lumelight3D-S25Ultra-*.apk` from [Releases](../../releases) and install it.
2. Allow the **camera** the first time 3D turns on (for eye tracking).
3. Settings › 3D Output = **Glasses-Free 3D (SpatialGlass film)**; pick the 3D Source that matches what your PC sends.

It has its own package (`com.limelight.glass.noirdebug`), so it installs next to other Lumelight/Moonlight builds.

### Getting a good picture

- Watch from **30–40 cm**. Much closer (about 20 cm) both eyes see the same view and it turns 2D.
- Hold the phone in landscape with the **front camera on the left**; 3D locks to that orientation (the other way round the colours split).
- If 3D looks doubled or inside-out, slide **3D tune › Phase** slowly to the sharpest point. If it breaks when you tilt the phone or your head, check that **Auto tilt** is on under **Auto ›**.

### Build

It is the `nonRoot_gameGlass` flavour (`src/glass/`). No Leia binaries are needed.

```
gradlew :app:assembleNonRoot_gameGlassDebug
```

The film's lens values (pitch 1.51207, slant −0.19057) were measured on an S25 Ultra (SM-S938N) and live in `GlassSettings`; other phones or films may need different values.

The original Leia tablet documentation is in [docs/README.leia.md](docs/README.leia.md).

---

Not affiliated with Samsung, the film's maker, Leia, Moonlight or Artemis. Licensed under GPLv3 like Moonlight.
