# LR4/2026.11.0 compatibility

Meowstache local mode is tested against the community firmware's
The firmware also adds optional waste identification, counts and weights.
[LR4/2026.11.0 release](https://codeberg.org/Joseph-DiGiovanni/esphome-litter-robot/releases/tag/LR4%2F2026.11.0),
built upstream with ESPHome 2026.10.2.

This release keeps every entity name, unit, state and command Meowstache
already relies on for the Litter-Robot 4, the cat tracker and the per-day
sleep schedules, so existing setups and Meowstache's on-phone history keep
working unchanged. The additions are the official Litter-Robot 3 packages
(now shipped from the same repository) and the refactored WasteSense™
odor-control package. The Android UI uses the same local-mode backend in its
demo.

## Upstream breaking changes

- **WasteSense™ was refactored out of the Cat Tracker into its own package,
  independent of the robot model.** Stock configurations
  (`litter-robot4-waste-sense.yaml`) are unaffected and keep the same entity
  names, including the `Odor Control` switch Meowstache already shows. Only
  custom YAML that included the old `odor-control.yaml` or
  `cat-tracker/waste-tracking/waste-sense.yaml` packages directly stops
  compiling: update those includes to the new `packages/waste-sense/` files
  before flashing. Upstream reports no data reset with this release: the cat
  tracker's learned weights, visit counters and the feces/urine counters keep
  their values.
- **`Odor Control Delay` maximum reduced from 30 to 10 minutes.** If your
  saved delay was above 10 minutes, re-check it after upgrading and set it
  again if the firmware clamped it. Meowstache never wrote this setting before
  this release; the new WasteSense settings below only offer the new 0–10
  minute range and clamp what they send, so the app cannot push an
  out-of-range value.

## New in this release, supported by Meowstache

- **`Odor Control Sensitivity` (1–10)** — new Device Settings entry for robots
  with WasteSense™: how large an odor rise must be before a visit is
  classified as feces. 5 is the stock threshold; lower values need a larger
  rise, higher values detect smaller ones.
- **`WasteSense Timeout` (0.5–5 min)** — how long the robot keeps watching for
  feces after the cat leaves before recording the visit as urine.
- **`Odor Control Delay` (0–10 min)** — how long the cat must be gone before a
  feces cycle starts.
- **Litter-Robot 3 `Cycle Delay` (select: 3, 7 or 15 minutes)** — the LR3
  hardware only accepts these three values. On such robots the Cycle Delay
  sheet now offers exactly them and saves the chosen one, instead of the
  Litter-Robot 4's 3–30 minute stepper (which stays for LR4s) and instead of
  the previous "no clean cycle delay control" error. The current delay is read
  back from either entity kind.
- **Litter-Robot 3 `Sleep` switch** — puts the robot to sleep right away and
  keeps it asleep (an 8-hour window the firmware refreshes while the switch is
  on) until it is turned off. Exposed as the Sleep Mode control on robots
  without the per-day sleep schedule; the per-day schedule editor is unchanged
  for robots that have it.
- **`Waste Drawer Cycles` sensor and `Reset Waste Drawer` button
  (Litter-Robot 3)** — the LR3 does not measure drawer level; the firmware
  estimates it as clean cycles since the drawer was last emptied (stored in
  flash, auto-reset when the robot goes from drawer-full back to Ready after a
  reset). The app shows that count on the robot's status card as a cycle
  count — not a made-up percentage — and can set it back to zero after you
  empty the drawer. The LR3's `Waste drawer full` state is now shown as a red
  "Drawer Full" like the Litter-Robot 4's, instead of raw status text.
- **Litter-Robot 3 `Night Light` and `Panel Lockout` switches** — already
  supported as fallback controls; they remain so now that the official LR3
  build ships them.

## Deferred

- **`Cat Sensor` (Litter-Robot 3)** — a raw, disabled-by-default diagnostic of
  the cat-sensor reading from which the firmware's weight detection is
  derived. Not shown; nothing in the app interprets it.
- **Per-cat `Feces`/`Urine` counts and weights (WasteSense™)** — still recorded
  by the firmware and preserved by the app, but not yet presented in
  dedicated charts or alerts, as in the previous release.
- **`Factory Reset` button** — deliberately not exposed; it erases the robot's
  calibration and settings.

## Also fixed in this Meowstache release

- **"Reset Robot" now always presses the firmware's `Reset` button.** The
  firmware's `Factory Reset` entity name ends in "Reset", and depending on the
  order Home Assistant lists a device's entities it could previously claim the
  plain `Reset` role, so "Reset Robot" would have factory-reset the robot.
  `Factory Reset` gets its own role and remains deliberately unexposed.

## Compatibility

Robot and cat discovery, per-cat weight/visit history, individual tracker
resets, Hopper Empty/Hopper Status, Auto Cycle and all existing local controls
are unchanged. Older supported firmware keeps working: the Litter-Robot 4
2026.10.x build, the Litter-Robot 3 build and its earlier dev branch with a
numeric cycle delay all still map, because the new entity mappings are
additions and the previous names remain preferred where both exist. Unknown
robot states are still shown as-is rather than turned into "Ready".
