# LR4/2026.11.0 compatibility

Meowstache local mode is tested against the community firmware's
[LR4/2026.11.0 release](https://codeberg.org/Joseph-DiGiovanni/esphome-litter-robot/releases/tag/LR4%2F2026.11.0),
built upstream with ESPHome 2026.10.2.

The baseline covers robot and cat discovery, per-cat weight/visit history,
individual tracker resets, Hopper Empty/Hopper Status, Auto Cycle, the sleep
schedule and the rest of the existing local controls. The release tag says LR4,
but the same source snapshot also ships the Litter-Robot 3 packages, which
Meowstache's local mode supports alongside the LR4; both builds' new entities
are covered below. The in-app demo keeps the previous 2026.10.0 entity set, so
older-firmware compatibility stays exercised; robots on either release map the
same way, and history saved on the phone is unaffected by a firmware upgrade.

## Upstream breaking changes

**WasteSense™ refactored into its own package.** Upstream moved the
VOC-based waste classification out of the Cat Tracker into a standalone,
robot-model-independent package. Only custom YAML configurations that include
the old `odor-control.yaml` or `cat-tracker/waste-tracking/waste-sense.yaml`
files directly are affected: those includes no longer exist, so they must be
updated to the new `waste-sense` packages (see the release's flashed configs)
before reflashing, or the WasteSense entities will not appear. The built-in
configs and every entity name are unchanged, so Meowstache's mapping needed no
changes. Upstream declares no data resets for this refactor.

**"Odor Control Delay" maximum reduced from 30 to 10 minutes.** Migration: the
firmware clamps a restored value above 10 minutes down to 10 after the update,
so users who had saved a longer delay get 10 minutes instead — re-check the
setting after upgrading. Meowstache now exposes the delay in the app with the
firmware's new 0–10 minute range and never writes it automatically, so there is
nothing to migrate on the phone.

No entities were removed or renamed in this release, and no upstream data
resets are declared beyond the custom-YAML case above.

## New features, supported

**Odor Control Sensitivity (LR4 WasteSense build)** — supported. A slider in
Device Settings (1–10, step 1; 5 is the firmware's stock detection threshold,
higher detects smaller rises, lower needs a bigger one). Sends the firmware's
`number/set_value` service on the robot's own entity.

**WasteSense Timeout (LR4 WasteSense build)** — supported. A slider in Device
Settings (0.5–5 minutes in half-minute steps; how long the firmware keeps
watching for feces after the cat leaves before recording the visit as urine).
The entity ships disabled in Home Assistant; until it is enabled on the robot's
device page, Meowstache's "More controls in Home Assistant" hint says so instead
of showing a slider that would fail.

**Odor Control Delay (LR4 WasteSense build)** — supported. The same settings
card exposes the delay (0–10 minutes in half-minute steps; how long the cat
must be gone before a feces cycle starts). Also disabled in Home Assistant by
default, with the same enable hint. Its reduced maximum is covered above.

**Sleep switch (Litter-Robot 3 build)** — supported. The LR3 firmware now has
a Sleep switch that puts the robot to sleep and keeps refreshing the window
until it is turned off. Controls › Sleep Mode turns it on and off with a
confirmation, and the robot shows "Sleeping" while it is on (the LR4's
"Sleeping" status now shows the same label instead of "Ready"). Per upstream it
is a manual control, not a schedule: for a nightly window the firmware's guide
recommends a Home Assistant automation, so Meowstache does not invent schedule
semantics for it.

**Cycle Delay select (Litter-Robot 3 build)** — supported. The LR3's cycle
delay changed from the alpha branch's number input to a select with exactly
"3 minutes", "7 minutes" and "15 minutes". Device Settings › Cycle Delay now
offers those three options and sets the firmware's select directly; other
values are refused with a clear message rather than silently rounded. Robots
on the older alpha number input keep working unchanged.

**Waste Drawer Cycles + Reset Waste Drawer (Litter-Robot 3 build, optional
package)** — supported. The LR3 does not measure drawer level, so the firmware
counts clean cycles since the drawer was last emptied. That count replaces the
meaningless "0%" under the waste indicator on robots that have it, and
Controls › Reset Waste Drawer sets the estimate back to zero (empty the drawer
first). "Waste drawer full" and the other LR3 states remain shown as-is, never
as Ready.

**Night Light and Panel Lockout switches (Litter-Robot 3 build)** — supported;
these names moved from the alpha branch into the released base config and
Meowstache already mapped them.

## Deferred

- **Per-cat Feces/Urine counts and weights**: mapped and preserved as before,
  but still without dedicated charts, lists or alerts. Unchanged from the
  previous release.
- **Cat Sensor (Litter-Robot 3 build)**: the raw diagnostic sensor is
  recognized and included in bug-report diagnostics, but has no dedicated
  display. It ships disabled in Home Assistant.
- **WasteSense Calibration Reset (LR4 WasteSense build)**: a diagnostic that
  clears the BME688 sensor's saved calibration and restarts the robot. Left
  to Home Assistant; Meowstache does not offer device-restarting diagnostics.
- **Environment sensors of the WasteSense build** (Temperature, Humidity,
  Indoor Air Quality, IAQ Accuracy, Pressure, CO2 Equivalent, Breath VOC
  Equivalent) and the LR4's binary "Night Light" sensor: not shown; nothing in
  Meowstache uses them yet.
- **Litter-Robot 5**: upstream's refactor is preparation for it, but no LR5
  firmware or entities exist yet, so there is nothing to support.

As before, Meowstache never flashes or updates firmware: adopt the robot in
ESPHome/Home Assistant and it reappears here. Back up Home Assistant before
reflashing; a firmware-side data reset (none is declared this release) cannot
be undone from the app, and the phone's own history stays independent.
