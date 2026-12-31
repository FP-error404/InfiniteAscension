# Milestone: Playable Base World v1.0

App version 0.5.0 (version code 5). Database schema 2.

## Scope delivered

- Player character separate from the Hero roster, with idle and four-direction walk animation.
- Virtual joystick: eight directions, normalized diagonals, multitouch, lifecycle aware.
- Collision with buildings and large props, inside fixed world bounds.
- Position persisted in Room through a non-destructive migration.
- Tap interaction driven by stored `RoomStatus`.
- Six interiors with their own background, title, Back button and real data.
- Living Heroes placed by activity: available by the Lobby, training by the Training ground,
  resting by Recreation. Expedition and dead Heroes are not shown.

## Out of scope

Crafting, forging, equipment, gacha, unlock or construction rules, expeditions, and any change
to the Hero state machine.

## Decisions

- **Depth:** the static world is composed once per room-state change. Characters are painted on
  it, and objects standing further forward are repainted inside each character's rectangle.
- **Hero capacity:** Heroes never stack. When a zone or room has no free spot left, the extra
  Heroes appear only in the roster lists. In the world a zone holds at least 8.
- **Heroes are not obstacles.** The player can walk past them.
- **Closed buildings:** Room has no field for a disable reason, so none is shown.

## Device checklist

Run these on a real device; unit tests cannot cover them.

- [ ] Upgrade over an installed 0.4.0 keeps Heroes, rooms and resources.
- [ ] Walk in all eight directions; releasing stops at once.
- [ ] Walk around every building; no walking through, no getting stuck.
- [ ] Hold the joystick and tap a building with a second finger.
- [ ] Enter the Lobby, open a Hero, press Back twice; the player has not moved.
- [ ] Send the app to the background while walking; on return the player is standing still.
- [ ] Close the app completely and reopen; the player is where it was left.
- [ ] Check the joystick and HUD on a device with a display cutout.
- [ ] Frame rate stays smooth on a low-end device while walking.

To see the five locked interiors before unlock rules exist, change a room's `status` to
`ACTIVE` with Android Studio's Database Inspector on a debug build.
