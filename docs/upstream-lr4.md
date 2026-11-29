# LR4/2026.11.0 compatibility

Meowstache local mode is tested against the community firmware's
[LR4/2026.11.0 release](https://codeberg.org/Joseph-DiGiovanni/esphome-litter-robot/releases/tag/LR4%2F2026.11.0),
built upstream with ESPHome 2026.10.2. This Android preview is `1.2.1-beta1`.

Upstream kept every existing entity name this time: nothing was removed or
renamed, so robot and cat discovery, per-cat weight/visit history, individual
tracker resets, sleep schedules, Hopper, Auto Cycle and the existing local
controls keep working without any change to saved data. The cat tracker's slots
("Cat N Weight", "Cat N Visits", "Set Cat N Weight", "Cat N Tracker Reset") are
unchanged, and the LR4's "Clean Cycle Delay" is still a 3-30 minute number.

## Breaking changes and migration

- **WasteSense moved out of the Cat Tracker into its own package.** The
  odor-control sensor logic now ships as a model-independent `waste-sense`
  package, in preparation for Litter Robot 5 support. This only affects custom
  YAML configurations that include the old `odor-control.yaml` or
  `cat-tracker/waste-tracking/waste-sense.yaml` files directly: switch those
  includes to the new `waste-sense` package before re-flashing. Built-in
  configs are unaffected. **Supported:** the exposed entity names ("Odor
  Control", "Odor Control Delay", and the new settings below) are unchanged,
  so Home Assistant and Meowstache keep working once the config is updated.
  Upstream declares no counter or history reset for this release, unlike the
  2026.10.0 cat-tracker rewrite; still back up Home Assistant before
  re-flashing. Meowstache's on-phone history is retained independently of any
  firmware-side reset.
- **"Odor Control Delay" maximum reduced from 30 to 10 minutes.** After
  upgrading, the firmware no longer offers a longer delay: a saved value above
  10 minutes cannot be kept, so re-check the setting and pick 0-10 minutes.
  Meowstache does not store this value, so there is no app-side data to
  migrate: the new WasteSense settings below read the limits (min/max/step)
  straight from Home Assistant, so a robot still on older firmware keeps its
  own 30-minute maximum until it is updated.

## New in this release, and what Meowstache does with it

Supported (each control appears only when the firmware exposes its entity):

- **Odor Control Sensitivity** (number, 1-10): how small a rise the waste
  sensor treats as feces; 5 is the firmware's default. Editable in the robot's
  Device Settings under "WasteSense".
- **WasteSense Timeout** (number, 0.5-5 min): how long to keep watching for
  feces after the cat leaves before the visit is recorded as urine. Same place.
- **Odor Control Delay** (number, 0-10 min): how long the cat must be gone
  before a feces cycle starts. Same place, honoring the reduced maximum.
- **Sleep** (switch, Litter-Robot 3): puts the robot to sleep right away and
  keeps it asleep until turned off - a manual control, not a schedule. Toggles
  in Device Settings with the other firmware switches.
- **Cycle Delay** (select, Litter-Robot 3): the new LR3 firmware replaced its
  cycle-delay control with a select offering 3, 7 or 15 minutes. Meowstache
  reads it as the robot's cycle delay and saves through the same Device
  Settings sheet (stepping only through the offered values); the older LR3
  alpha's "Cycle Delay" number keeps working.
- **Waste Drawer Cycles** (sensor) and **Reset Waste Drawer** (button,
  Litter-Robot 3): the LR3 has no drawer-level sensor, so the firmware counts
  clean cycles since the drawer was last full. The robot's card shows that
  count instead of a percentage, and Device Settings can reset it.
- **Night Light** and **Panel Lockout** (switches, Litter-Robot 3): these
  names were already mapped for the LR3 alpha build, and now also match the
  main LR3 firmware's own switches.

Deferred:

- **Cat Sensor** (sensor, Litter-Robot 3): a raw diagnostic load reading whose
  units upstream documents as unconfirmed. Not shown in the app; it stays
  reachable in Home Assistant, and Meowstache's mapping leaves it alone rather
  than guessing at a meaning.
- Litter Robot 5 is why upstream refactored WasteSense, but no LR5 entities
  ship in this release, so there is nothing to support yet.

The Android demo's pretend Home Assistant gained the WasteSense entities, and
the project's Home Assistant mock now emulates firmware 2026.11.0, so these
paths are covered by the usual unit, mock and emulator checks. Firmware without
the WasteSense sensor keeps working exactly as before.
