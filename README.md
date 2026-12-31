| Your hearing test in… | …your EQ out |
|---|---|
| ![EverEQ audiogram entry: left and right ear, nine points from 250 Hz to 8 kHz, drawn as an audiogram chart (a made-up audiogram)](docs/screenshots/2-audiogram.jpg) | ![EverEQ result: ten bands per ear with a bar behind each boost, START and clip-safe EQ gain, the shape of the curve, and Save a copy, Guide me and Put on player (from the same made-up audiogram)](docs/screenshots/3-result.jpg) |

*The audiogram in these pictures is made up.*

# EverEQ: tune your Eversolo to your hearing and your headphones

A free Android app that runs right on your Eversolo streamer.

1. **Your hearing test, turned into an EQ.** Tap in your audiogram, on the player's screen or from your phone or PC (by casting or PC control), and EverEQ works out a Parametric EQ for it, each ear its own curve.
2. **Find your headphones.** Type the model, pick a profile from the AutoEq database, and EverEQ loads it onto your player. Over-ear headphones for now.
3. **Import and export your EQ.** Save each config as its own file, or copy one straight from another Eversolo. The Eversolo's own backup doesn't include EQ.

**Every time, EverEQ makes a new config, then reads it back and checks every band.** It never changes or deletes the ones you have.

> "I woke up to the best Christmas EVER today. EverEQ. I'm 66 and like you say, just when I can afford stuff my hearing goes. ... I have played around with the PEQ FIR for almost a year now, asking ChatGPT to assist with settings. I just could not get it to sound better. I took my Audiogram this morning, installed the APK. Absolute bliss. The music sounds like I remember it."<br>
> **Nils H.**

> [!TIP]
> **New in 1.0.5: a tinnitus filter, for when you have ringing in your ears.** Music was more comfortable to me with it on, and I'd love to know if it is for you too. You don't need an audiogram. [Here's how to try it](#find-your-tinnitus-pitch), step by step, with test tones to find your pitch. Then tell me how it went: "no different" helps too. It's experimental, and not a treatment or medical advice.

> [!IMPORTANT]
> **Not a hearing aid or medical advice. Start at a low volume.** EverEQ gives you a careful starting point, made from the standard "half-gain" rule. Adjust by ear.

Had a hearing test? Then you have a chart that shows exactly which frequencies you hear less well than you used to. Your Eversolo has a proper 10-band Parametric EQ that can lift exactly those frequencies. **EverEQ connects the two.** No hearing test? Start with your headphones instead.

- **Enter your audiogram on the player's screen:** left ✕ and right ○ ear, nine points from 250 Hz to 8 kHz (1.5, 3 and 6 kHz included), in 5 dB steps. Leave a point blank if it wasn't tested.
- **Get your EQ:** gentle (50%) or full (100%), a little bass lift, each ear its own curve or both averaged. Every band stays at the Eversolo's own frequency, so you only type gain and Q.
- **Put on player:** one tap and EverEQ creates the config on your Eversolo, every band, Independent EQ and EQ GAIN set. You pick the name.
- **Follow along on your phone:** scan the QR code and the band list opens in your phone's browser, so it sits next to you while the Eversolo shows its EQ screen.
- **Find your headphones:** search the AutoEq database by brand and model, and pick whose measurement to use when there are several. EverEQ adds the profile as a new config, all bands and EQ GAIN set.
- **Import and export EQ:** save each config as its own file (the Eversolo's own backup doesn't include EQ) and import it on any Eversolo. Have two? Copy a config straight from the other one on your network.
- **Check it landed:** EverEQ reads the config back and compares every band on both rows, the EQ GAIN and the switches, and says in plain words what differs.
- **Every EQ config on your player:** curves, EQ GAIN and what's switched on, left and right.

**It never changes or deletes your configs.** Pick **Put on player** and EverEQ creates a NEW config with your bands (you choose the name), then checks it. Or enter the EQ yourself on the Eversolo's own EQ screen, and EverEQ checks your work. Picking the config for an output, and deleting configs, stay with you on the Eversolo's EQ screen.

[![Downloads to date](https://img.shields.io/github/downloads/malbers/evereq/total?label=downloads%20to%20date&color=2ea043)](https://github.com/malbers/evereq/releases)

> **Made by Michael Albers.** I make honest videos about budget audio equipment, including a lot of Eversolo DMP-A6 how-tos. If you like this app, come find more on my YouTube channel: **[youtube.com/@malbers](https://www.youtube.com/@malbers)**
>
> **Enjoying EverEQ?** It's free. If you'd like to support it, you can [buy me a coffee](https://paypal.me/malberseversolo) or [subscribe to my YouTube channel](https://www.youtube.com/@malbers?sub_confirmation=1). Either one keeps me going. Thank you!

**Contents**

- [Why did I build this?](#why-did-i-build-this)
- [What you get](#what-you-get)
- [Find your headphones](#find-your-headphones)
- [Find your tinnitus pitch](#find-your-tinnitus-pitch)
- [Import and export](#import-and-export)
- [How it works out your EQ](#how-it-works-out-your-eq)
- [What it never does](#what-it-never-does)
- [Works on](#works-on)
- [Download](#download)
- [How to Install](#how-to-install)
- [Updating](#updating)
- [What's new](#whats-new)
- [Feedback](#feedback)
- [Donate](#donate)
- [Licence](#licence)
- [Other Eversolo apps I made](#also-from-me)

## Why did I build this?

The Eversolo's EQ can do exactly what a hearing test asks for. In practice almost nobody uses it that way, because getting from the chart to the settings is maths, and typing 20 bands in by hand is where the mistakes creep in. A band set on the left row and not the right. A Q of 0.7 where it should be 1.4. You don't hear those mistakes as mistakes. You just decide the EQ doesn't work.

So I built a free app for three things:

- **For anyone with a hearing test:** it does the maths, puts the EQ on your player, then checks every band. **The point is simple: hear the detail that's already in your music, at a normal volume, without turning everything up.**
- **For anyone who listens on headphones:** good EQ profiles for hundreds of headphones are already out there, free. Getting one onto an Eversolo meant typing in ten bands by hand. Now you pick your model, and it's on your player.
- **For anyone who wants to keep their EQ settings:** I run two Eversolos, and I wanted a simple way to export and import EQ configs, on the same player and across players. The Eversolo's own backup doesn't include EQ, so EverEQ does it: one file per config, or straight from one player to the other over your network.

## What you get

From your hearing test to an EQ on your player, each step its own screen. The button top left takes you back a step and says where it goes; the gear on the first screen opens Settings.

### 1. Your EQ configs

Every EQ config on your player, with its curve (left and right), its EQ GAIN and what's switched on: Parametric EQ, FIR, Graphic EQ. **Curve | Bands** switches to every band, with a bar behind each gain showing how much it lifts. **Import / export** copies configs in and out ([below](#import-and-export)).

| The curve | Every band |
|---|---|
| ![EverEQ config list with Audiogram 50% selected: left and right curves, EQ gain −7.0 dB; other configs labelled FIR, PEQ off or their EQ gain](docs/screenshots/1-configs-curve.jpg) | ![The same config as a band table: gain and Q for the left and right rows, with a bar behind each boost](docs/screenshots/1-configs-bands.jpg) |

### 2. Enter your audiogram

Nine points per ear: 250, 500, 1k, 1.5k, 2k, 3k, 4k, 6k and 8k Hz, in dB HL, the numbers on your hearing test. Tap a point, then use the **−5 dB / +5 dB / Not tested** buttons to set it. (If your remote has arrow keys, **▲▼** change a value by 5 dB and **◀▶** move between points.) Your audiogram is drawn as you go.

Choose **gentle (50%)** or **full (100%)**, the **bass lift** (+3, +2 or off), and **each ear its own curve** or **both averaged**.

Not every test covers every point. A point left blank is filled in from the other ear, or between its neighbours, and the result says which.

### 3. Your EQ, calculated

The 10 bands for each row, all type Peak, with two EQ GAIN values:

- **START HERE:** about as loud as EQ off. Start here.
- **Clip-safe:** never clips, but plays quieter.

Tap the **?** to see what they mean. Too quiet? Raise EQ GAIN the same on both rows, 1 dB at a time, never above 0.

Then the **HOT check**: play your most bass-heavy track loud. If [EverSignal](https://github.com/malbers/eversignal)'s Level page shows HOT, take EQ GAIN down 1 dB. **Save a copy** keeps one on the player, in Download › EverEQ.

### 4. Put it on the player

Tap **Put on player**. EverEQ suggests a name (Audiogram 50%), or type your own, and it creates a **new** config on your Eversolo with every band, Independent EQ and EQ GAIN set. Then it checks it, band by band. Your other configs are never changed.

![Put on player: makes a new EQ config on this player with these bands, Independent EQ on (L and R rows) and EQ gain −7.0 dB; the name box suggests Audiogram 50% 2, with Cancel and Create config](docs/screenshots/7-put-on-player.jpg)

It lands straight on the check ([5](#5-check-it)), with a green bar to say it's on your player. On the Eversolo's own EQ screen, it's all there: every band, Independent EQ and the EQ gain.

![The Eversolo's own Parametric EQ screen showing the config EverEQ made: EQ gain −7.0 dB and the ten Peak bands, the 8 kHz band selected at +10.0 dB, Q 1.4](docs/screenshots/10-eversolo-eq.jpg)

**Rather enter it yourself?** **Guide me** lists six short steps for the Eversolo's EQ screen. Step 1: scan the QR code, and the full band list opens on your phone, so it's right there while you type. **Leave every frequency as it is.**

![EverEQ's steps for the Eversolo EQ screen, with a QR code that opens the band list on your phone](docs/screenshots/4-guide.jpg)

Leave EverEQ and come back: it opens on the same step.

### 5. Check it

EverEQ reads your configs again, finds the one you made, and compares every band on both rows, the EQ GAIN and the switches. A band left out, a Q that doesn't match, a row that's switched off: it tells you which, in plain words.

![EverEQ check: a green bar says Audiogram 50% 2 is on this player. Everything matches: config found, Parametric EQ on both rows, EQ gain −7.0 dB on both rows, L and R rows 10 of 10. Two last steps: pick it for your output, and the HOT check](docs/screenshots/5-check.jpg)

One thing it can't see is which output uses the config. On **Configure output EQ**, make sure your output is on with your new config picked.

## Find your headphones

No hearing test needed. Every headphone has its own sound, with some frequencies louder or quieter than others. The [AutoEq project](https://github.com/jaakkopasanen/AutoEq) has worked out EQ profiles that even that out, from measurements by oratory1990, crinacle, Rtings and others. EverEQ puts them on your Eversolo.

1. On the first screen, tap **Import / export**, then **Headphone database**.
2. **Type a brand and model.** Matches show up as you type.
3. **Tap your headphones, then pick a profile.** Popular models have several, one per source that measured them. Not sure? Import two and compare.
4. Tap **Import this profile** and keep the suggested name, or type your own.

| Type your model… | …pick a profile |
|---|---|
| ![Headphone database search: focal clear typed, with Focal Clear, Focal Clear Mg, Focal Clear MG Professional and Focal Clear (Focal Clear Mg earpads) as matches](docs/screenshots/11-headphone-search.jpg) | ![Four profiles for the Focal Clear Mg, from oratory1990, crinacle, Kuulokenurkka and Rtings, each with its EQ gain; oratory1990 picked; Import this profile](docs/screenshots/11-headphone-profiles.jpg) |

EverEQ creates a **new** config with the profile's bands, the same for left and right, and sets EQ GAIN to the profile's own pre-amp. Then it reads it back and checks it. Last step: pick it for your headphone output on **Configure output EQ**.

![The Eversolo's own EQ screen showing the imported Focal Clear Mg (oratory1990) config: EQ gain −6.8 dB, Parametric EQ on with the headphone's curve, Independent EQ off](docs/screenshots/11-headphone-eversolo-eq.jpg)

- **It will play quieter.** The lower EQ GAIN leaves room for the boosts. Turn the volume up a little when you compare it with EQ off.
- **Over-ear headphones only for now,** no in-ears.
- **Your hearing or your headphones, one at a time.** The audiogram EQ and a headphone profile are separate configs. EverEQ doesn't combine them.
- **It needs the internet,** to get the headphone list and the profiles from GitHub.

## Find your tinnitus pitch

*Experimental. Not a treatment or medical advice.*

EverEQ has a tinnitus filter: a narrow notch, or a gentle boost, right at the pitch of your ringing. An owner, Nick B., suggested it. **You don't need an audiogram to use it.**

**Does it help?** Music was more comfortable to me with it on. I have mild tinnitus myself, and playing "Aja" by Steely Dan, 4:30 to 5:30 was more comfortable with the notch on. I couldn't tell any difference in the ringing itself, and that's one song and one pair of ears. So I'd like to know what it does for you.

> [!IMPORTANT]
> **Start at a low volume, and stop if your tinnitus gets worse.** If your ringing is in one ear only, beats in time with your pulse, or came on suddenly, see a doctor.

### 1. Find your pitch with the test tones

Play them on your phone, a computer or your Eversolo, on headphones if you can. **Press play for all nine tones, one after the other.** Pause or skip back whenever you like.

https://github.com/user-attachments/assets/bb810599-d50c-489d-97a2-32366b8047f8

Want one tone for longer, or on your player? Tap to download it, or [download them all](https://raw.githubusercontent.com/malbers/evereq/main/docs/tones/evereq-test-tones.zip) (30 seconds each), unzip, and copy them to your player.

[**3 kHz**](https://raw.githubusercontent.com/malbers/evereq/main/docs/tones/3-khz.mp3) · [**4 kHz**](https://raw.githubusercontent.com/malbers/evereq/main/docs/tones/4-khz.mp3) · [**5 kHz**](https://raw.githubusercontent.com/malbers/evereq/main/docs/tones/5-khz.mp3) · [**6 kHz**](https://raw.githubusercontent.com/malbers/evereq/main/docs/tones/6-khz.mp3) · [**7 kHz**](https://raw.githubusercontent.com/malbers/evereq/main/docs/tones/7-khz.mp3) · [**8 kHz**](https://raw.githubusercontent.com/malbers/evereq/main/docs/tones/8-khz.mp3) · [**10 kHz**](https://raw.githubusercontent.com/malbers/evereq/main/docs/tones/10-khz.mp3) · [**12 kHz**](https://raw.githubusercontent.com/malbers/evereq/main/docs/tones/12-khz.mp3) · [**14 kHz**](https://raw.githubusercontent.com/malbers/evereq/main/docs/tones/14-khz.mp3)

1. **Turn your EQ off** and start with the volume low. The tones are quiet on purpose.
2. **Play 3 kHz first.** Set a comfortable volume, then leave it alone.
3. **Go up from there** and pick the tone closest to your ringing. Between two? Go for the middle.
4. **Check half and double that number too.** By ear it's easy to be an octave off, so if you picked 8 kHz, listen to 4 again as well.
5. **Different in each ear?** Do one ear at a time and write down both.

**Never turn it up for a tone you can't hear.** It can still be loud enough to hurt your ears. A filter up there wouldn't do anything for you either, so go lower. And this isn't a hearing test: phones and headphones all play these a little differently.

### 2. Set the filter

1. In EverEQ, tap **New from audiogram**.
2. **Have an audiogram?** Enter it as usual. **No audiogram?** Leave every point blank.
3. Tap **Tinnitus** at the bottom of the screen.
4. Pick **Notch** or **Boost**. Not sure? Start with Notch.
   - **Notch** takes 15 dB out of a narrow band (half an octave) at your pitch.
   - **Boost** lifts that same band by up to 4 dB.
5. **Set your pitch** with − and +, for each ear, anywhere from 1 to 16 kHz. Leave an ear on **None** and it gets no filter. (With both ears averaged, there's one pitch for both.)
6. Tap **Done**, then **Calculate**.

With an audiogram, the filter is added to your hearing EQ. A notch undoes your hearing boost around that pitch, so music can sound a little duller there. A boost never takes the total past +10 dB. Without an audiogram, the filter is all you get: no hearing boost and no bass lift.

### 3. Put it on your player

1. Tap **Put on player** and keep the suggested name, for example **Tinnitus notch 8k**, or **Audiogram 50% notch 8k** with an audiogram. EverEQ makes a **new** config and checks every band. Your other configs stay as they are.
2. On the Eversolo's EQ screen, open **Configure output EQ**, make sure your output is on, and pick the new config.
3. **Want to hear that it's working?** Play the tone closest to your pitch on the Eversolo, at a low volume. With the notch on it should be a lot quieter than with your EQ off.

### 4. Compare it fairly

1. **Pick what you compare with.** With an audiogram, that's your normal EverEQ config without the filter (no config yet? Set Tinnitus to **Off**, calculate, and put that one on your player too). Without an audiogram, it's EQ off.
2. **Same song, same volume,** a few minutes with each. A boost plays a little quieter overall, because EQ GAIN goes down to make room for it. Match the loudness by ear first, or the louder one wins.
3. **Then a minute of silence.** Notice whether your ringing is the same, softer or worse.
4. **Try it on another day too.** One session doesn't say much.

### 5. Switch back

Go to **Configure output EQ** and pick your normal config again, or turn EQ off for that output. That's it, nothing else on your player has changed. If you don't want to keep the filter's config, delete it on the Eversolo's own EQ screen. For your next calculation, set **Tinnitus** back to **Off**.

### Tell me how it went

In EverEQ, **Settings › Send feedback**. What helps me most: your Eversolo model, headphones or speakers, the pitch you set, notch or boost, and whether music was more pleasant with it on, with it off, or no different. "No different" is just as useful. Please leave your hearing test numbers out.

## Import and export

The Eversolo's own backup doesn't include EQ. EverEQ does, one config at a time.

- **Export** (the Export tab) saves the configs you tick, all of them unless you untick some, each as its own file, named after it: `Download › EverEQ › exports › My Tune 2026-12-15.json`. Keep them as a backup, or copy one to a USB stick for another Eversolo or a friend.
- **Files in Download** lists every config in the export files on this player. Pick one, then **Import this config**.
- **From another Eversolo:** have two? Tap **Find on network** (or **Type an IP**) and EverEQ lists the other player's configs. It remembers the player for next time.

Only the config you pick is copied, always as a **new** config: EverEQ suggests the original name (with a 2 if it's taken), then reads the copy back and compares it to the original. Nothing on the other player changes. A FIR filter's file isn't part of an export, so FIR is turned off in a copy and EverEQ says so.

| Import | Export |
|---|---|
| ![Import / export, Import tab: from Files in Download (8 configs) or another Eversolo (DMP-A6, 192.168.1.236); My Tune picked; Import this config](docs/screenshots/8-import-selected.jpg) | ![Export tab: to Files in Download, one .json file per config; every config on this player ticked, Select none; Export 9 configs](docs/screenshots/8-export.jpg) |

| Name it… | …done |
|---|---|
| ![Import a config: copies My Tune from the file My Tune 2026-12-15.json into a new EQ config on this player; the name box suggests My Tune 2, with Cancel and Import](docs/screenshots/8-import-name.jpg) | ![Back on the config list: a green bar says My Tune 3 is on this player, everything matches the original, next: pick it under Configure output EQ, with Details; My Tune 3 selected, Parametric EQ off (FIR is turned off in a copy)](docs/screenshots/8-import-done.jpg) |

## How it works out your EQ

A cautious, standard starting point:

- **Half-gain:** hearing loss above 20 dB HL counts, and the target boost at each point is half of it, times the strength you pick, capped at +10 dB.
- **The Eversolo's own bands:** the 10 bands stay at their usual frequencies, so you only type gain and Q. 31.5 Hz and 16 kHz stay flat.
- **Solved together:** the 250 Hz to 8 kHz bands (Peak, Q 1.4) overlap, so EverEQ works out their gains together until the curve fits all nine points as closely as it can. 1.5, 3 and 6 kHz are reached through the overlap of their neighbours. EverEQ never cuts.
- **A bass lift** at 63 and 125 Hz (Q 0.7). EQ GAIN turns everything down while only the treble gets boosted back, so without it, EQ on sounds thinner than EQ off.
- **EQ GAIN is never above 0 dB.** START follows where music carries its level. Clip-safe is minus the highest point of the curve, minus 1 dB.

It's a starting point, not a fitting. Adjust by ear.

## What it never does

- **Never changes or deletes your configs.** Besides reading, EverEQ can send exactly two things to the player's API: create a new config, and save the bands into the config it just created. Nothing else, by design: no rename, no delete, no reset, no output assignment.
- **Keeps your hearing numbers at home.** Your audiogram is stored in EverEQ's own storage on the Eversolo. Results and exports you save go to `Download › EverEQ` on the player. Nothing is uploaded.
- **The phone link stays on your home network.** While the steps are on screen, the Eversolo itself serves one page, behind a random key that changes every time. It stops when you leave the steps.
- **Goes online for two things, both on GitHub.** Once a day it asks whether there's a new version. And when you open **Headphone database**, it downloads AutoEq's headphone list (kept for a week) and the profiles for the headphones you tap. Your audiogram and your configs are never sent.
- **Looks for another Eversolo only when you tap Find on network,** and only on your home network.
- **No accounts, no analytics, no Google services.**
- **Heads-up:** the Eversolo's Download folder is visible on your home network if you share the player's storage.

## Works on

Only tested on the Eversolo DMP-A6 (Gen 1 and Gen 2) on firmware 1.6.40. Other models may handle EQ differently: if you try it on yours, tell me through **Settings › Send feedback** whether it works.

## Download

Get **EverEQ-1.0.5.apk** from the [latest release](https://github.com/malbers/evereq/releases/latest).

## How to Install

**What you're doing:** an `.apk` file is an Android app. The Eversolo runs Android underneath, so it can install apps that aren't in its app store, usually called "sideloading". It takes a couple of minutes and you only do it once.

**For Options B and C:** your computer and the Eversolo must be on the same home network.

### Option A: from a USB thumb drive

No network needed.

1. **Copy `EverEQ-1.0.5.apk` onto a USB thumb drive** (FAT32, exFAT or NTFS, which covers almost any drive).
2. **Plug it into a USB port on the back of the Eversolo.**
3. **Open the Files app**, pick the USB drive in the list on the left, and go to the folder with the APK.
4. **Tap the `EverEQ-1.0.5.apk` file, then Install.** If it asks to allow installs from unknown sources, turn that on for Files.
5. **Tap Done**, then find **EverEQ** in the **Apps** tab.

### Option B: the Eversolo's upload page

1. **Find the Eversolo's address.** On the Eversolo, go to **Settings > Network Settings > Transfer**. Under **Method 1** it shows a web address that starts with `http://` and ends in `:9587`.

   ![Eversolo Transfer screen, Method 1](docs/install/1-transfer-screen.jpg)

2. **Open that address on your computer** in any browser, including the `:9587` at the end. The Eversolo's upload page opens. Click **Upload Apk** at the right.

   ![Eversolo web upload page with the Upload Apk button](docs/install/2-upload-page.jpg)

3. **Send the app.** Click **Select APK File** and choose the `EverEQ-1.0.5.apk` file from your Downloads folder. It uploads and installs by itself.

   ![Select APK File](docs/install/3-select-apk.jpg)

4. **Find it on the Eversolo** in the **Apps** tab on the home screen.

### Option C: copy it over the network, then tap to install

1. On the same **Transfer** screen, **Method 2** shows a network share address for Windows (starts with `\\`) and Mac (starts with `smb://`).
2. Open it on your computer: in Windows File Explorer type the `\\` address in the address bar; on a Mac use **Go > Connect to Server** with the `smb://` address (choose **Guest** if asked).
3. Copy the APK into any folder on the Eversolo, for example `Download` on the SSD.
4. On the Eversolo, open the **Files** app, go to that folder and tap the `EverEQ-1.0.5.apk` file. Tap **Install**.

5. **Tap Open** to start it now, or **Done** and find it later in the **Apps** tab.

### Is this file really from me?

Every official release is signed with the same key. If you want to check a copy you got somewhere else, its SHA-256 certificate fingerprint should be:

```
771e5316a26ab884a46b88d9c4706281ef57735f19a6c84f2eef923a6e134b25
```

An APK with a different signer did not come from here.

## Updating

EverEQ checks for a new version once a day when you open it. When there is one, a pill shows at the top right: tap it to see what's new, then **Download**, then **Install**. **Settings › Updates › Check now** does the same on demand. Turn on **Beta updates** in Settings to get test builds before they're released.

![EverEQ Settings: Updates (Check now), Beta updates, Release notes, Feedback and My other apps; About on the right](docs/screenshots/6-settings.jpg)

## What's new

**1.0.5** (31 December 2026)
- **A tinnitus filter!** Set the pitch of your ringing and EverEQ puts a narrow notch or a gentle boost right there, with or without an audiogram. Experimental, not a treatment. [Here's how to use it](#find-your-tinnitus-pitch). Thanks to Nick B. for the idea.
- **Read the notes on your phone!** Release notes now have a **Read on phone** button: scan the code for the full page, how-to included.

**1.0.4** (23 December 2026)
- **Find your headphones!** Type your model, pick a profile from the AutoEq database, and EverEQ puts it on your Eversolo as a new config, then checks every band. Over-ear headphones for now. Thanks to Václav H. for the idea.
- **Copies are always yours!** Import the player's built-in config and the copy is now a normal config of your own, so you can delete it.

**1.0.3** (16 December 2026): a whole new look. I focused on functionality first, then did this design pass, to more closely match the Eversolo's own look and feel.
- **Boosts at a glance!** A bar behind each band's gain shows how much it lifts, in that ear's colour.
- **No more pop-ups!** You name a new config in EverEQ's own panel, and a green bar tells you when it's on your player.
- **Pick what you export!** The new Export tab lists every config, all ticked, so you can save just the ones you want.
- **Choose your path!** Put on player does it for you, or Guide me walks you through it. One **?** explains EQ GAIN and clip-safe.
- **Lists scroll!** Swipe, use the remote or a mouse wheel to see every config, with no more paging.
- **My other apps!** Settings now lists my other free Eversolo apps, each with a code to scan.

**1.0.2** (15 December 2026)
- **Put on player!** EverEQ now makes the EQ config on your Eversolo for you. Keep the suggested name or type your own, and it checks every band after. It only ever adds a new config; it never changes or deletes yours.
- **Import and export EQ!** Save each config as its own file and import it on any Eversolo. Have two? Copy straight from the other one on your network.
- **Home in one tap!** The Configs button top left takes you back to your list from any screen, freshly read from the player.
- **Too quiet?** Tap START HERE on the calculated EQ to see how to raise EQ GAIN safely, the same on both rows.
- **Send feedback!** In Settings, scan the code with your phone to open EverEQ's own form. Your model and version are filled in.

**1.0.1** (14 December 2026), the first release
- **EQ from your audiogram!** Type your hearing test in on the player's screen, all nine points from 250 Hz to 8 kHz. EverEQ works out a Parametric EQ on the Eversolo's own band frequencies, so you only type gain and Q.
- **Enter it with your phone beside you!** Step by step, with a QR code that opens the band list on your phone over your home network. Nothing goes to the internet.
- **Did it land?** EverEQ reads your config back and checks every band.
- **Every EQ config at a glance!** Curves, EQ GAIN, and Export all.
- **Pick up where you left off!** EverEQ reopens on the same step.
- **Read-only, always!** EverEQ never changes anything on your player.

## Feedback

Questions, ideas, or "it works on my model"? In EverEQ, **Settings › Send feedback** shows a code: scan it with your phone and the [feedback form](https://docs.google.com/forms/d/e/1FAIpQLSemg0dfX2BoVpBT1dYWCGqZhf9Grfe-TKG4T0LSL_Q0ETTarA/viewform) opens with your model and version filled in. No account needed, and I read every one. Please don't put your hearing test numbers in it. You can also [open an issue](https://github.com/malbers/evereq/issues), or leave a comment under one of my [Eversolo videos](https://www.youtube.com/@malbers).

## Donate

EverEQ is free. If it helps you hear your music better, you can [buy me a coffee](https://paypal.me/malberseversolo) or [subscribe to my YouTube channel](https://www.youtube.com/@malbers?sub_confirmation=1). Thank you!

## Licence

Apache-2.0. See `LICENSE`, `NOTICE` and `THIRD_PARTY.md`. EverEQ is an independent app, not made by or affiliated with Eversolo.

## Also from me

- **[EverSignal](https://github.com/malbers/eversignal):** see every bit of your music, from the file to your DAC, and whether it's bit-perfect. Its Level page is the HOT check for EverEQ.
- **[AddMyCoverArt](https://github.com/malbers/addmycoverart):** find the back cover, booklet and disc art for your albums, right on the Eversolo.
- **[FixMyRips](https://github.com/malbers/fixmyrips):** fix the tags and track numbers on CDs you ripped on the Eversolo.

On the player: **Settings › My other apps**, with a code to scan for each.

![My other apps: EverSignal, AddMyCoverArt and FixMyRips, each with its icon, a short description and Free; EverSignal picked, with a QR code to open it on your phone](docs/screenshots/9-other-apps.jpg)
