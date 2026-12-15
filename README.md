| Your hearing test in… | …your EQ out |
|---|---|
| ![EverEQ audiogram entry: left and right ear, nine points from 250 Hz to 8 kHz, drawn as an audiogram chart (a made-up audiogram)](docs/screenshots/2-audiogram.jpg) | ![EverEQ result: ten bands per ear, START and clip-safe EQ GAIN, and the shape of the curve (from the same made-up audiogram)](docs/screenshots/3-result.jpg) |

*The audiogram in these pictures is made up.*

# EverEQ: tune your Eversolo to your hearing

**Your hearing test, turned into an EQ for your Eversolo.** A free Android app that runs right on your Eversolo streamer. Tap in your audiogram on the player's screen (or from your phone or PC, by casting or PC control), and EverEQ works out a Parametric EQ for it, walks you through entering it on the Eversolo's own EQ screen, then reads it back and tells you if every band landed.

> [!IMPORTANT]
> **Not a hearing aid or medical advice. Start at a low volume.** EverEQ gives you a careful starting point, made from the standard "half-gain" rule. Adjust by ear.

Had a hearing test? Then you have a chart that shows exactly which frequencies you hear less well than you used to. Your Eversolo has a proper 10-band Parametric EQ that can lift exactly those frequencies. **EverEQ connects the two.**

- **Every EQ config on your player:** curves, EQ GAIN and what's switched on, left and right. **Export them all** to a file, since the Eversolo's own backup doesn't include EQ.
- **Enter your audiogram on the player's screen:** left ✕ and right ○ ear, nine points from 250 Hz to 8 kHz (1.5, 3 and 6 kHz included), in 5 dB steps. Leave a point blank if it wasn't tested.
- **Get your EQ:** gentle (50%) or full (100%), a little bass lift, each ear its own curve or both averaged. Every band stays at the Eversolo's own frequency, so you only type gain and Q.
- **Follow along on your phone:** scan the QR code and the band list opens in your phone's browser, so it sits next to you while the Eversolo shows its EQ screen.
- **Check it landed:** EverEQ reads the config back and compares every band on both rows, the EQ GAIN and the switches, and says in plain words what differs.

**It never changes or deletes your configs.** Pick **Put on player** and EverEQ creates a NEW config with your bands (you choose the name), then checks it. Or enter the EQ yourself on the Eversolo's own EQ screen, and EverEQ checks your work. Picking the config for an output, and deleting configs, stay with you on the Eversolo's EQ screen.

[![Downloads to date](https://img.shields.io/github/downloads/malbers/evereq/total?label=downloads%20to%20date&color=2ea043)](https://github.com/malbers/evereq/releases)

> **Made by Michael Albers.** I make honest videos about budget audio equipment, including a lot of Eversolo DMP-A6 how-tos. If you like this app, come find more on my YouTube channel: **[youtube.com/@malbers](https://www.youtube.com/@malbers)**
>
> **Enjoying EverEQ?** It's free. If you'd like to support it, you can [buy me a coffee](https://paypal.me/malberseversolo) or [subscribe to my YouTube channel](https://www.youtube.com/@malbers?sub_confirmation=1). Either one keeps me going. Thank you!

**Contents**

- [Why did I build this?](#why-did-i-build-this)
- [What you get](#what-you-get)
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

So I built a free app that does the maths, walks you through the entry, then checks your work.

**The point is simple: hear the detail that's already in your music, at a normal volume, without turning everything up.**

## What you get

EverEQ follows five steps, each its own screen.

### 1. Your EQ configs

Every EQ config on your player, with its curve (left and right), its EQ GAIN and what's switched on: Parametric EQ, FIR, Graphic EQ. **Show bands** lists every band. **Export all** saves the whole list to `Download › EverEQ › exports` on the player.

| The curve | Every band |
|---|---|
| ![EverEQ config list with a Parametric EQ config selected: left and right curves, EQ GAIN −8.0 dB; other configs labelled FIR or PEQ off](docs/screenshots/1-configs-curve.jpg) | ![The same config as a band table: frequency, gain and Q for the left and right rows](docs/screenshots/1-configs-bands.jpg) |

### 2. Enter your audiogram

Nine points per ear: 250, 500, 1k, 1.5k, 2k, 3k, 4k, 6k and 8k Hz, in dB HL, the numbers on your hearing test. Tap a point, then use the **−5 / +5 / Not tested** pills to set it. (If your remote has arrow keys, **▲▼** change a value by 5 dB and **◀▶** move between points.) Your audiogram is drawn as you go.

Choose **gentle (50%)** or **full (100%)**, the **bass lift** (+3, +2 or off), and **each ear its own curve** or **both averaged**.

Not every test covers every point. A point left blank is filled in from the other ear, or between its neighbours, and the result says which.

### 3. Your EQ, calculated

The 10 bands for each row, all type Peak, with two EQ GAIN values:

- **START:** about as loud as EQ off. Start here.
- **Clip-safe:** never clips, but plays quieter.

Then the **HOT check**: play your most bass-heavy track loud. If [EverSignal](https://github.com/malbers/eversignal)'s Level page shows HOT, take EQ GAIN down 1 dB. **Save to Download** keeps a copy on the player.

### 4. Enter it on the Eversolo

Five short steps for the Eversolo's EQ screen. You make a new config, turn on Independent EQ for a curve per ear, set EQ GAIN, then each band's gain and Q. **Leave every frequency as it is.** The QR code opens the full band list on your phone, so it's right there while you type.

![EverEQ's five steps for the Eversolo EQ screen, with a QR code that opens the band list on your phone](docs/screenshots/4-guide.jpg)

Leave EverEQ and come back: it opens on the same step.

### 5. Check it

EverEQ reads your configs again, finds the one you made, and compares every band on both rows, the EQ GAIN and the switches. A band left out, a Q that doesn't match, a row that's switched off: it tells you which, in plain words.

![EverEQ check: Everything matches. Config found, Parametric EQ on both rows, EQ GAIN −8.0 dB on both rows, L and R rows 10 of 10](docs/screenshots/5-check.jpg)

One thing it can't see is which output uses the config. On **Configure output EQ**, make sure your output is on with your new config picked.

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
- **Talks to the internet once a day, and only to GitHub,** to ask whether there's a new version. That check sends nothing about you.
- **No accounts, no analytics, no Google services.**
- **Heads-up:** the Eversolo's Download folder is visible on your home network if you share the player's storage.

## Works on

Built and checked on the Eversolo DMP-A6 (Gen 1 and Gen 2) on firmware 1.6.40. Other Eversolo models with the same EQ screen should work. Tell me if yours does.

## Download

Get **EverEQ-1.0.1.apk** from the [latest release](https://github.com/malbers/evereq/releases/latest).

## How to Install

An `.apk` file is an Android app, and the Eversolo runs Android underneath, so it can install apps that aren't in its app store. It takes a couple of minutes and you only do it once. It's the same as installing EverSignal, and [EverSignal's install guide](https://github.com/malbers/eversignal#how-to-install) has pictures for every step.

**The quickest way, from a USB thumb drive:**

1. Copy `EverEQ-1.0.1.apk` onto a USB thumb drive and plug it into a USB port on the back of the Eversolo.
2. Open the **Files** app, pick the USB drive on the left, and go to the APK.
3. Tap the file, then **Install**. If it asks to allow installs from unknown sources, turn that on for Files.
4. Find **EverEQ** in the **Apps** tab.

**Over your network:** on the Eversolo, **Settings › Network Settings › Transfer** shows a web address ending in `:9587`. Open it on your computer, click **Upload Apk** and pick the file. It installs by itself.

### Is this file really from me?

Every official release is signed with the same key. If you want to check a copy you got somewhere else, its SHA-256 certificate fingerprint should be:

```
771e5316a26ab884a46b88d9c4706281ef57735f19a6c84f2eef923a6e134b25
```

An APK with a different signer did not come from here.

## Updating

EverEQ checks for a new version once a day when you open it. When there is one, a pill shows at the top right: tap it to see what's new, then **Download**, then **Install**. **Settings › Check for updates** does the same on demand. Turn on **Beta updates** in Settings to get test builds before they're released.

![EverEQ Settings: Check for updates, Beta updates (off), Release notes, and About](docs/screenshots/6-settings.jpg)

## What's new

**1.0.1** (14 December 2026), the first release
- **EQ from your audiogram!** Type your hearing test in on the player's screen, all nine points from 250 Hz to 8 kHz. EverEQ works out a Parametric EQ on the Eversolo's own band frequencies, so you only type gain and Q.
- **Enter it with your phone beside you!** Step by step, with a QR code that opens the band list on your phone over your home network. Nothing goes to the internet.
- **Did it land?** EverEQ reads your config back and checks every band.
- **Every EQ config at a glance!** Curves, EQ GAIN, and Export all.
- **Pick up where you left off!** EverEQ reopens on the same step.
- **Read-only, always!** EverEQ never changes anything on your player.

## Feedback

Questions, ideas, or "it works on my model"? [Open an issue](https://github.com/malbers/evereq/issues), or leave a comment under one of my [Eversolo videos](https://www.youtube.com/@malbers).

## Donate

EverEQ is free. If it helps you hear your music better, you can [buy me a coffee](https://paypal.me/malberseversolo) or [subscribe to my YouTube channel](https://www.youtube.com/@malbers?sub_confirmation=1). Thank you!

## Licence

Apache-2.0. See `LICENSE`, `NOTICE` and `THIRD_PARTY.md`. EverEQ is an independent app, not made by or affiliated with Eversolo.

## Also from me

- **[EverSignal](https://github.com/malbers/eversignal):** see every bit of your music, from the file to your DAC, and whether it's bit-perfect. Its Level page is the HOT check for EverEQ.
- **[AddMyCoverArt](https://github.com/malbers/addmycoverart):** find the back cover, booklet and disc art for your albums, right on the Eversolo.
- **[FixMyRips](https://github.com/malbers/fixmyrips):** fix the tags and track numbers on CDs you ripped on the Eversolo.
