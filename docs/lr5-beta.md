# Litter-Robot 5 (beta)

This branch adds first support for the Litter-Robot 5 and 5 Pro through the manufacturer's cloud (the normal
"Whisker cloud" sign-in). **It has not been tried on a real Litter-Robot 5**: it was written from
[pylitterbot](https://github.com/natekspencer/pylitterbot), the library behind Home Assistant's Litter-Robot
integration, which reads the Litter-Robot 5 from a different API than the Litter-Robot 4. Expect rough edges, and
please report what you see.

Keep the official app installed: this is a test build.

## What should work

- The robot shows up next to any Litter-Robot 4 on the same account: status, waste drawer and litter levels,
  Wi-Fi, firmware versions, sleep schedule (read-only), LitterHopper status.
- Controls: clean cycle, power, reset, panel lock, globe light mode and brightness, panel brightness, cycle delay,
  rename, and Replace Filter (which also resets the robot's own filter counter).
- Activity and visits: pet visits with their weight, clean cycles, cat detections and interrupted cycles feed the
  same history, charts and alerts as the Litter-Robot 4. Anything else the robot reports is listed under its own
  name (for example "Litter low").
- Pets and their weights come from the same pet profiles as before.

## Known gaps

- No camera or video for the Litter-Robot 5 Pro.
- The LitterHopper can't be switched on or off, and firmware updates can't be checked or started (the robot
  updates itself).
- The sleep schedule can't be edited.
- Visit lengths are probably missing: the Litter-Robot 4's are worked out from rows the Litter-Robot 5 may not send.
- No instant notifications for the Litter-Robot 5: its state is read on each refresh (the background check runs
  every 30 minutes).
- Only the newest activity is fetched on first use (up to about 1,000 rows); it then grows on the phone.
- Local mode (ESPHome firmware) for the Litter-Robot 5 is not part of this beta.

## Reporting a problem

1. Do the thing that doesn't work (open the robot, send the command, wait for the refresh).
2. Open **Account › Litter-Robot 5 diagnostics** and save the file.
3. Send it with a short description of what you expected: a GitHub issue, or meowstache.app@gmail.com.

The file is also useful when everything works: it shows what a real robot reports, which is how the gaps above get
closed.

### What the file contains

- What the servers return for your Litter-Robot 5: its state, settings, and the newest activity rows.
- How Meowstache read it (the status it shows, how each activity row was understood).
- The requests the app made to the Litter-Robot 5 API since it was started, with their answers and errors.

Before the file is written, the app replaces serial numbers, account, pet and event ids, names (yours, the robot's,
your pets'), email addresses, links, the time zone, network details and everything about the Litter-Robot 5 Pro's
camera with placeholders such as `<serial-1>`. Your password and sign-in tokens are never in it. It does keep visit
times and weights, which are what we need to see. Nothing is sent anywhere by the app: the file only leaves your
phone when you share it, so have a look at it first.
