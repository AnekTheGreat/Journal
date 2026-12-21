## 2.9.9 - 21 December 2026

Events and birthdays remind you now, and each kind has its own switch.

- **A reminder when an event starts.** An event with a time reminds you at that time. An all-day event reminds you at 9:00 on its first day. Tap the reminder and the journal opens.
- **A birthday reminder every year.** Each birthday reminds you at 9:00 on the day, and the next year's is set as soon as one arrives. A 29 February birthday falls on the 28th in the years without one.
- **Two switches under Settings > Reminders.** Events and birthdays each have a switch of their own, so one kind can be off while the other stays on. Turning one off cancels only its reminders; the plans stay where they are.
- **A nicer reminder.** Each kind has its own colour and its own notification channel, the event's note is shown in full, and tapping opens the journal. Reminders are set again after a restart, a clock change or an update, and a restored backup brings its reminders too.
- **The plan sheet says when.** When you write or edit a plan, a small line says when its reminder will come, or that reminders are off.
- **Android asks once.** On Android 13 and later the journal asks for permission the first time there is a plan to remind you about. If it was refused, Settings > Reminders shows a hint and a button that opens the phone's notification settings.

## 2.9.8 - 20 December 2026

Tips go through Google Play when the journal comes from Play.

- **A Play copy pays through Google Play Billing.** Tap an amount in Support and the Play Store's own sheet opens. The tip unlocks nothing, the same as before.
- **The sideloaded APK keeps Stripe.** A copy installed from the releases page is not distributed by Play and cannot use Play Billing, so it opens the five Stripe pages as before.
- **Chosen by where the app was installed from.** The journal asks the phone which installer placed it; there is no setting to get out of step.

## 2.9.7 - 15 December 2026

Videos swipe from one to the next, with the photos.

- **One viewer for the day's photos and videos.** Tap a video and it still plays full screen with
  the phone's own controls. Swipe left for the next photo or video of that day, or right for the
  one before; the count at the top shows where you are.
- **A video lets go when it leaves the screen.** Swiping to another item pauses the video and
  clears the file, so the next photo or video starts cleanly. The seek bar at the bottom of the
  player is left alone, so moving inside a video still works.
- **Back closes the viewer.** The phone's Back button now closes the photo and video viewer, the
  same way Done does.
- **Open in another app** is still at the bottom right of a video.

## 2.9.6 - 15 December 2026

Photos no longer close the journal, and a problem says why.

- **Photos no longer close the app.** The list drew every thumbnail from the full-size photo, so a
  day with a few 12 MP pictures asked Android for hundreds of megabytes at once and it shut the
  page down. The app now makes two small copies of each photo in the background - a thumbnail for
  the list and the grid, and a screen-sized copy for the viewer - and the original is never loaded
  into the screen.
- **Saving and the birthday check no longer fight over the same file.** They ran on different
  threads and could write the same day at once, which left a half-written file: the day opened
  empty and the next save wrote over it. All reads and writes now wait their turn, and every file
  is written through a temporary copy, so a day cannot be lost.
- **A picked photo cannot put old words back.** Attachments are added to the day as it stands now,
  not to a copy read a moment earlier, so what was typed while the photo copied is kept.
- **Voice recording starts on the main thread**, where Android's recorder needs to be made, and the
  WebView is released when the screen goes, so the journal uses less memory.
- **A problem is written down.** If the app ever closes unexpectedly again, the reason is kept and
  shown on the next open with a Copy button, so it can be sent back and fixed.

## 2.9.5 - 15 December 2026

Writing is smooth, and the app no longer closes itself.

- **Typing does the work once, not twice.** The writing box was measured twice for every letter,
  and the page asked where the caret was even when the note was short enough to fit on the screen.
  It measures once now, and only when there is something to scroll, so a long entry no longer
  stutters under the pen.
- **The journal no longer stops while it reads FamTM's birthdays.** That read ran on the thread that
  draws the screen, so coming back to the journal waited for another app to answer before the first
  frame could be drawn. It runs in the background now, and the birthdays still arrive.
- **A photo can no longer close the app.** The page runs in a part of Android that is shut down when
  it runs out of memory, and a full-size photo is the usual reason; the journal used to go down with
  it. The shell now builds a fresh WebView and draws the page again, so the worst a big photo can
  cost is the screen being redrawn.
- **Smaller things.** The photo viewer no longer asks the phone to keep a full-size copy of the
  photo in a layer of its own, a photo whose name holds `#` or `?` opens instead of showing nothing,
  and an error in the page says so instead of leaving a half-drawn screen.

## 2.9.4 - 14 December 2026

Photos open in the journal and swipe from one to the next.

- **A photo opens in the journal.** Tapping a photo used to hand the file to another app, so the
  journal disappeared. It now fills the screen over the day, with Done at the top and the count of
  the day's photos at the bottom.
- **Swipe left or right.** Swipe left for the next photo of that day, or right to go back to the
  one before. The first and the last photo pull back a little, so the ends of the day can be
  felt. Only the day's images take part: videos keep their own player and other files still open
  in another app.
- **Nothing else changed.** The bounce fix of 2.9.3 and everything else in the journal are as they
  were.

## 2.9.3 - 14 December 2026

The page stays still while the note is written.

- **The note no longer bounces upwards.** 2.9.2 moved the day by the overflow of every keystroke,
  with the floor of the screen taken from the visual viewport - which the WebView also pans when it
  reveals the caret. Each keystroke therefore measured from wherever the page had just been moved
  to, and the line in hand was lifted again and again. The day's own box is the only frame of
  reference now, the caret's line is set one line clear of the keys, and a line already clear of
  them is not scrolled at all.
- **Writing past the last line cannot drag the screen up.** The day scrolls inside itself and stops
  there, so the end of a long note no longer passes the scroll on to the page - which the WebView
  answers by sliding the whole screen, back bar and all, out of the top of the phone.
- **Nothing else changed.** The room under the last line, the day ending above the keyboard and
  everything else in the journal are as they were in 2.9.2.

## 2.9.2 - 3 December 2026

The line being written stays above the keyboard.

- **The page follows the caret.** 2.4 kept the keys out of the page but left the scroll where it
  was, so a note longer than the screen went on being written at its bottom edge: each new line
  slid under the keyboard and was gone before it could be read. Every keystroke now asks where the
  caret is and moves the page just enough to leave a band of air under the line in hand - and the
  same happens when a day is opened and the first tap lands partway down an old entry.
- **Room under the last line.** While a note has the keyboard the page keeps space beneath it, so
  the sentence being typed can be lifted clear of the keys instead of being pinned to the bottom
  edge of the screen.
- **Nothing to install.** This one is in the screen, so it arrives over the air the next time the
  journal opens.

## 2.9.1 - 25 November 2026

Every new birthday a file holds arrives now, however many birthdays are already here.

- **A new birthday is never written over an old one.** Loading a file matched an entry to a
  birthday already in the journal on the same month and day when the name did not match, so a new
  person who shared a day with one already here was written over that row: the old birthday changed
  name and nothing was added. In a family of many birthdays that is no coincidence, so the more old
  birthdays a journal had, the fewer of the file's new ones came in. Only the same name corrects a
  row now, and everybody else is added beside the ones already here.
- **What a file brings stays.** A birthday that came from a file is still kept in line with FamTM by
  Re-check, but Re-check no longer takes it out. The list FamTM publishes can be older or shorter
  than a backup carried from elsewhere, and those birthdays used to be removed again on the very
  next open - which read as the file not being allowed to add anything while old birthdays were
  present.
- **A file made here travels as FamTM's.** Birthdays a file brought are marked as FamTM's list when a
  file is saved here, so a file saved on one phone and loaded on another keeps the same meaning.
- **Nothing else about the exchange changed.** A birthday typed in this journal is still never
  touched, a name and a day still arrive rather than a whole entry, and a Re-check still corrects and
  removes the ones that came from a live read.

## 2.9 - 25 November 2026

The birthdays can be carried across by hand, in a file, when the two apps cannot read each other.

- **A birthdays file.** Transfer has two new rows. Save a birthdays file writes everyone's name and
  day into one JSON file, wherever the phone's own Save dialog points. Load a birthdays file reads
  one back and adds what is missing - the manual half of the exchange, for a phone where this copy of
  the journal cannot read FamTM at all.
- **A FamTM backup is that file too.** FamTM's Transfer > Export everything writes
  `family-tree-backup.json`, and loading it here brings across everyone alive whose born date has a
  day and a month: missing ones are added, and one that came from FamTM and has changed since is
  corrected where it already is. A year on its own, or a month with no day, has no birthday to keep.
- **Only birthdays move.** Entries, photos and voice notes are not in that file and are not touched
  by it. A birthday already here is never added twice, and nothing is ever taken out: a file that is
  short is not a family that lost somebody.
- **The tap says what it did.** The line names the birthdays added and corrected, and where the file
  came from - FamTM's backup, or one saved here.

## 2.8 - 25 November 2026

Re-check brings a change made in FamTM across, instead of only ever adding.

- **A corrected birthday is corrected here.** The exchange used to append and nothing else: a day
  put right in FamTM arrived as a second birthday beside the old one, a person renamed there came
  in as a stranger, and someone taken out of FamTM stayed on the calendar for good. Re-check now
  brings the ones that came from FamTM back in line with the list FamTM publishes - the same name
  and day is left alone, a changed name or day is changed where it already is, and one FamTM no
  longer lists is taken out.
- **The tap says what it did.** The line under the card named only the birthdays it added, so a tap
  after a correction or a removal read as "Already up to date" - a button that seemed to do
  nothing. It now names each thing it changed: added, corrected, no longer in FamTM.
- **A read that breaks says so.** A call that threw used to answer with nothing at all, and the
  page read that as a FamTM that was read fine and has nobody in it. It now says the list could not
  be asked for and that nothing was changed.
- **What you typed is yours.** Only birthdays that came from FamTM are kept in line; a birthday
  entered in this journal, and every event, is never touched.
- **An empty FamTM never empties the journal.** Taking birthdays out happens only against a list
  that has somebody in it, so an older FamTM that has not written its own list yet cannot take
  every imported birthday with it.

## 2.7 - 25 November 2026

The birthdays card says Re-check, so an updated FamTM is read again in one tap.

- **The tap is written on the card.** The card in Plans has always read FamTM's list again when
  tapped, but nothing on it said so - a count with a cake beside it read like a sentence about
  FamTM. It now carries a pill on the right that says Re-check, which is the thing to press after
  someone is added or a day is corrected in FamTM.
- **Add while something is waiting.** When FamTM holds birthdays this journal has not got, the same
  pill says Add and the card stays rose, so the tap that brings new people in is named as well. A
  FamTM this copy cannot read says Try again; a phone without FamTM offers no pill at all.
- **The settings row says the same.** Under Settings > Journal the birthdays row now reads
  "Re-check FamTM, and share the ones typed here back".
- **Nothing about the exchange changed.** A name and a day still come across, a birthday already
  here is still never added twice, and this journal's birthdays are still published back for
  FamTM to read.

## 2.6 - 25 November 2026

A birthday added in FamTM is offered, not hunted for.

- **The card says when FamTM has new ones.** The birthdays card in Plans used to read the same
  whether there was nothing to bring across or three people added this week - a plain "8 in FamTM ·
  5 here". It now counts the ones this journal does not have yet, turns rose, and offers them: "Add
  3 new birthdays from FamTM". One tap brings them in, and the same line, with the same count, is
  in Settings under Journal.
- **Coming back from FamTM asks straight away.** The read that runs when the journal returns to the
  screen shared the short limit that keeps tab changes quiet, so a birthday added in FamTM while the
  journal was open could be missed until the next open. That one ask is never held back now.

## 2.5 - 21 November 2026

No restart under the keyboard, and no notes from a screen the app has left behind.

- **Typing no longer begins the journal again.** Showing the keyboard counted as a configuration
  change the app had to rebuild itself for: the activity was replaced, the page was loaded from the
  top underneath the keys, and the day being written went with it. The window now handles the
  keyboard, a rotation and a split screen itself, and keeps the page it is already drawing - and if
  the system rebuilds the app anyway, the page comes back as it was instead of starting over.
- **A screen older than the app is never drawn.** The shell served any over-the-air copy that
  existed; it now serves one only while it is newer than the page inside the install. An old copy
  kept on a phone from a stale download is thrown away before the first draw, so the journal cannot
  open on an old screen and announce that screen's version.
- **What's New stays off anything being written.** It waits for an open day to close, and a page
  older than the app around it says nothing at all, so the sheet can never land on the first
  sentence again.
- **The old notes are gone.** That version's entry has been removed from the screen entirely, so
  there is no leftover sheet left to appear.

## 2.4 - 13 November 2026

The page ends where the writing does, and the keys stay out of it.

- **No empty box under the note.** The writing box was a fixed height whatever was in it - a short
  day left a band of empty screen below it, a long one scrolled inside a page that was already
  scrolling. It is now as tall as the words in it, and the page ends just under the last line.
- **The keyboard no longer covers the words.** From Android 15 the phone lays the keys over the app
  instead of shortening it, so the line being typed finished underneath them. While the keys are up
  the day is as tall as the part of the screen they are not using, with a band of air under the
  line you are on.
- **Nothing to install.** Both of these are in the screen, which arrives over the air the next time
  the journal opens.

## 2.3 - 9 November 2026

Videos play in the journal, and a quiet update stops interrupting.

- **A video opens where it is.** Tapping one used to hand the file to another app; on a phone with
  nothing that plays MP4s that was a toast and an attachment nobody could watch. It now opens full
  screen over the day with the phone's own controls, and **Open in another app** is still one tap
  away.
- **No more blinking under the first sentence.** A check that finished just after launch used to
  load the new screen underneath the keyboard, and the fresh screen then put What's New over the
  words being typed. A quiet update now waits for the next start, which is what the app always
  promised; an update you ask for still swaps straight away.
- **The notes wait for the day.** If a day is open, or a field has the keyboard, What's New arrives
  when the day is closed rather than on top of it.

## 2.2 - 9 November 2026

The popups stop coming back.

- **What's New opens once.** It opens only when the journal is genuinely newer than the last screen
  it showed you, instead of whenever the version merely differed - which also meant a screen that
  went back to an earlier copy asked again, over and over.
- **Closed is closed.** Leaving the journal with the sheet open used to count as never having read
  it. It counts as read the moment it appears, so the next launch is quiet.
- **Nothing else returns either.** The welcome and the tour were already marked on the way in, and
  they still are; the notes stay one tap away under Settings, Updates.

## 2.1 - 8 November 2026

The whole family on the Other apps list.

- **Five apps, not three.** My Hub, FamTM, SideCut, MeasureT and UNote: the same five the rest of
  the family lists. My Hub had been removed in 1.9.10 for having no store page, and UNote was never
  added.
- **A tap that goes somewhere.** UNote's address was not in the shell, so the row could not open
  anything even if the page had listed it. It is in the shell now, and the row opens UNote's page in
  the phone's own browser. The other addresses open the release each app installs from, because
  only SideCut's Play listing is live.
- **One list, said four ways.** The card, the sheet, the Guide line and the tab summary all name the
  same five apps.

# Patch notes

What changed, newest first. Every release ships as a signed APK for a phone and the same build as
an AAB for Play Console, made by
[release.yml](.github/workflows/release.yml) on a `v*` tag. The app's own updater reads those
releases, so a release is also the update every installed copy is offered.



## 2.0 — November 7, 2026

**Two numbers, and a quieter bar.**

- The version is 2.0: a major and a minor, no third number. 1.9.10 and 1.9.11 were the last of
  the three-part numbers.
- The top bar keeps only the heart and the gear. Backing up, moving to a new device and checking
  for updates are all in Settings, where they already were, and the gear is the last button on the
  right.
- A screen that does not arrive in one piece is no longer fetched again on every launch and every
  return. It is tried once, and again only on a check you asked for, or after six hours.
- The welcome, the tour and What's New are kept by the app as well as by the screen, so a cleared
  cache cannot bring the same popup back on every launch.

## 1.9.11 — November 7, 2026

**The update that kept coming back.**

- A screen that does not arrive in one piece is no longer fetched again on every launch and every
  return. It is tried once, and again only on a check you asked for, or after six hours.
- The welcome, the tour and What's New are kept by the app as well as by the screen, so a cleared
  cache cannot bring the same popup back on every launch.
- No version here ends in ten: 1.9.11 follows 1.9.9, and the build number the phone compares has
  room for any part, so an update always installs over the one before it.

## 1.9.10 — November 6, 2026

**My Hub is off the Other apps list.**

- Other apps, and the card in Support that leads to it, list the three apps beside this one
  that a tap can install: FamTM, SideCut and MeasureT. My Hub has no store page, so a tap on
  it went somewhere that could not install anything.
- The Guide's line for Other apps says the same three.
- This one is in the page: it arrives the next time the app opens, with nothing to install.

## 1.9.9 — November 6, 2026

**A welcome, a tour, and a Guide under the gear.**

- A first launch opens on a welcome: three lines on what the journal is for, and two buttons,
  Show me around and Skip. Shown once, marked seen when it appears rather than when it closes.
- The tour is five steps - writing a day, the three tabs, the gear, backups and updates - with
  Next, Back and Skip. It draws in the settings sheet, so it uses the same card as the rest of
  the app and closes without leaving the journal anywhere else.
- Settings gains a Guide tab: the same tour, the welcome, and every feature in one list.
- What's New waits behind the welcome, so a new phone is not met by two popups at once.

## 1.9.8 — November 6, 2026

**One gear, and the whole family in it**

### Changed

- Settings is one sheet, behind a gear in the top bar, cut into tabs: Journal, Transfer, Updates,
  Support and Other apps. The row of tabs scrolls sideways, and keeps the place you scrolled it to
  instead of snapping back to its first tab.
- Other apps is the whole family in one list: FamTM, My Hub, SideCut and MeasureT.
- The ... , heart and arrow in the top bar still work; the gear is the one place that holds
  everything.

Page only, so it arrives over the air.


## 1.9.7 — November 6, 2026

**The birthdays arrive together**

### Fixed
- **A family's birthdays arrived as one.** Importing from FamTM gave each birthday an id made from
  the clock, and the whole list is saved in one loop inside the same millisecond: every birthday
  after the first was given an id the one before it already had, so each save replaced the last.
  Eight birthdays in FamTM arrived as one, and the next open did exactly the same again. A new plan
  now takes an id no other plan has, so the list arrives whole.
- **They are drawn in the calendar.** Every imported birthday is a birthday plan on its month and
  day in every year, in rose beside the tan of a day with an entry.

### Unchanged
- Still on the phone only: FamTM's living family, a name and a day each, read through its read-only
  provider, with this journal's own birthdays published back the same way.


## 1.9.5 — November 6, 2026

**The birthdays card reports what FamTM actually holds**

### Fixed
- **Three different things all read as "nothing new".** No FamTM, FamTM that cannot be read, and a
  FamTM that was read and has nobody in it were indistinguishable on the card. The shell now answers
  with the FamTM version, the number of birthdays it offers and the number already kept, and the card
  draws that: an empty list is reported as an empty list rather than as a failed exchange.
- **The counts are visible.** The card reads N in FamTM and M here, so the difference between an
  exchange that works and one with nothing to carry is on the screen.
- **The tap says it in a sentence.** Up to date, nobody with a birthday in FamTM yet, or the versions
  of both apps when the list could not be read.

### Unchanged
- Birthdays still add themselves on open and when Plans is opened, nothing is uploaded, and the rose
  colour in the calendar, the provider back to FamTM and the plan sheet are as they were in 1.9.4.


## 1.9.4 — November 6, 2026

**Birthdays add themselves, and a birthday is rose rather than tan**

### Changed
- **The birthdays arrive without a tap.** The page reads FamTM when the journal opens and whenever
  Plans is opened, and adds every name and day that is not in the journal yet. It is the same call
  the card made, so an existing birthday is still never added twice, and the read is bounded to once
  every thirty seconds so a tab change cannot repeat it.
- **The card in Plans is a status line now.** It reads Following FamTM with the number of birthdays
  held, and keeps the three-way answer - not installed, installed but unreadable, or N new - when the
  list cannot be read.
- **A birthday has its own colour in the calendar.** Days with a journal entry keep the tan fill; a
  birthday is filled rose, and a day with both stays rose with the dot that means a plan. A key under
  the grid names the two colours.

### Unchanged
- Only living people are in FamTM's list, so only living people arrive. Nothing is uploaded, the
  provider here still publishes this journal's birthdays back to FamTM, and the plan sheet, the
  durations and the tip heart are as they were in 1.9.3.


## 1.9.3 — November 6, 2026

**The birthdays card now says which of the three things happened**

### Fixed
- **"FamTM is not installed" was said for two other problems as well.** The card had one failure
  message and three ways to reach it: no FamTM on the phone, FamTM on the phone whose list this app
  could not read, and a list it read that was empty. The app now looks the FamTM package up first,
  reads its version, and only then asks for the list - so the sentence on the card matches what
  actually happened.
- **The journal's own version is named when the read fails.** The screen arrives over the air while
  the asking lives in the app, so an older app with the newest screen behaves exactly like a broken
  one. The message now names both versions, which is the difference between "update the app" and
  "something is wrong with the list".
- **An empty list is no longer treated as a refusal.** A FamTM that answers with an empty list is a
  FamTM with nothing in it, and the card says that instead of blaming the install.

### Unchanged
- The provider here still publishes this journal's birthdays back to FamTM, names and days only, and
  the plan durations, the tip heart and the screen are as they were in 1.9.2.


## 1.9.2 — November 6, 2026

**The birthdays arrive: the journal now asks Android for FamTM's list**

### Fixed
- **Sync birthdays did nothing on a phone that has FamTM.** Android 11 and later hide one app from
  another unless the first names it, and UJournal never named FamTM: the query to
  content://com.FamTM.app.birthdays/list was refused and the card in Plans said FamTM was not
  installed. The app now declares FamTM - the package and the one provider it reads - so the same
  tap brings the birthdays across.
- **A screen written before this one still works.** The page only changes its own notes and its
  version; the import, the plans and the calendar are untouched by it.

### Unchanged
- The provider here still publishes this journal's birthdays back to FamTM, names and days only, and
  the plan durations and the tip heart are exactly as they were in 1.9.1.


## 1.9.1 — November 6, 2026

**Birthdays both ways, a plan that asks how long, and a quieter tip jar**

- **The birthdays sync both ways.** The exchange used to be one-sided: FamTM published a list and the journal could only read it. The app now publishes its own birthdays at `content://app.ujournal.birthdays/list`, in exactly the shape FamTM publishes, so FamTM reads what is typed here the same way this app reads what FamTM keeps. The card in Plans is now **Sync birthdays**, and one tap does both halves: FamTM's get added and the journal's get shared back.
- **Only names and days travel, on the phone.** No upload, no account, no second thing to type. FamTM's own side of the exchange is its app; the journal now holds up its end of the same contract.
- **A plan asks how long, not when it ends.** The second clock that asked for an end time is gone: a plan picks **30 min, 1 hour, 2 hours, 3 hours, 5 hours or All day** from tan chips and the end time is worked out from the start. A plan running past midnight stops at 23:59 rather than reading as one that ends before it began.
- **The tip jar is one heart.** The Support card is gone from the journal list; supporting the app is the ♥ at the top right, beside the menu, with the same five amounts behind it.
- **Tan and native throughout.** Fields are the app's own card colour with no browser chrome, the duration chips are tan when chosen, and the sheets line up with the rest of the app.

## 1.9.0 — November 5, 2026

**Birthdays from FamTM are one button, and a new screen says what changed**

- **One button, not a card.** The Plans tab used to end with a card *about* the birthdays FamTM was holding; it is now a single button under **New plan** — *Add N birthdays from FamTM* — and that button is the whole of the feature.
- **What's New, in the screen's own words.** The first time a new screen runs, a popup lists what changed in it, with the version marked read when the popup is closed — its own button, the backdrop, or the phone's back — and not when it is built. It appears once per screen version.
- **The notes travel inside the screen.** Nothing is fetched to read them: a screen that arrives over the air brings its own account of what changed.
- **Nothing else changed.** The button and the popup are both in the page, so this release is taken over the air: a copy on 1.8.1 installs nothing to get either.

## 1.8.1 — November 5, 2026

**MeasureT, called by its name**

- **The app list no longer says Compass EDC.** The fourth app there is **MeasureT** — elevation, location, the level, the converter and currency — and tapping it still opens the same listing, because the package keeps its original name.
- Nothing else changed: the birthdays from FamTM, the Plans tab without the Support card and the over-the-air updates are exactly as they were in 1.8.0.

## 1.8.0 — November 5, 2026

**Birthdays from FamTM, marked every year on the calendar**

- **The birthdays come across from FamTM.** When FamTM is installed and has birthdays, the Plans tab offers them: one tap brings over the name and the day for everyone alive, and from then on each one is marked on the calendar every year without being entered again.
- **They arrive as ordinary birthday plans**, so one can be renamed, moved or deleted like any other, and a birthday already in the journal is never added twice.
- **Only the name and the day travel.** FamTM hands over the same short list its own reminders keep — no photos, no notes — and the journal only ever reads it, so nothing in FamTM can be changed from here.
- **The Support card is gone from Plans.** That tab is about what is coming up: the new-plan button, the days ahead, and the birthdays. The tip jar is still on the journal screen.
- **Updates arrive on their own.** A new screen is now compared with the screen this copy is drawing rather than with the app's version number, so a release that only changes wording installs itself the next time the journal is opened — even when the app number has not moved at all.
- **An app update is offered once.** Tapping Later is no longer undone by the next launch; ⟳ asks again whenever it is pressed.

## 1.7.0 - one journal, opened straight away

### Removed
- **The shelf.** "Your journals", "Start a new journal", "All journals" and the back arrow that led
  to them are gone. UJournal is one journal now: the app opens on the timeline and the ＋ button is
  the first thing to press. Books already on a phone are folded into one on the first launch after
  this update - every day, every attachment and every calendar plan is kept, a day that appeared in
  two books is put aside rather than overwritten, and a backup made before this version still
  restores.
## 1.6.3 - updates take themselves, and they take a moment instead of a minute

### Changed
- **A new screen installs itself.** A page update used to be *offered*: the journal found it and
  then stood still behind a sheet until someone tapped **Update now**. It is taken as soon as it is
  found now - the screen is one file and installing nothing, so there was never anything to
  consent to. The one exception is a day being written in: an update arriving mid-sentence waits,
  and the next time the journal comes back it goes in.
- **It checks more than once.** The check ran once per launch, so a journal left open on a desk
  could sit on yesterday's screen for days. It now also runs when the journal comes back to the
  front, at most once every ten minutes, so a new release lands on the next glance rather than the
  next relaunch.
- **The check can no longer hang.** Every address it reads redirects - the newest-release manifest
  to a signed asset host, the asset to its own CDN - and the old 12-second connect and 25-second
  read timeouts meant one stalled redirect looked like an update that never arrives. They are four
  and eight seconds now: still generous for a 1 KB manifest and a 42 KB page, and a check that does
  run out simply says nothing and tries again later, instead of holding a connection open.
- **The app itself still asks.** A release that changed the shell cannot install itself without the
  permission that got UJournal flagged as a dropper, so that one still opens the release page - and
a copy Play delivered is still offered neither.

## 1.6.2 - the other apps open their Play listings

### Changed
- **"Check out the other apps" goes to the Play Store.** Each row used to open that app's GitHub
  releases page, which is where the APKs are kept for sideloading, not where anyone installs an
  app. Every row now opens the app's own Play listing, addressed by the package name it is
  published under - the one address that survives a renamed repository. The addresses still live
  in the app rather than the page, so an over-the-air screen can list the apps without choosing
  where a tap goes.
- **A listing that is not up yet says so, in Play's own words.** FamTM is published
  (`com.familytree.app`); the journal, My Hub, SideCut and Compass EDC answer with Play's "not
  found" page until they are published, which is a truer answer than a download link.

## 1.6.1 - your journal, and the tabs that are always there

### Fixed
- **The book is yours, not the app's.** The journal the app starts for you was called "My Journal",
  which read as though it belonged to UJournal instead of to the person writing in it. It is now
  called "Your Journal", and a book still carrying the old default is renamed once on the next
  launch - the entries, the attachments and the plans in it are untouched, and a name you chose
  yourself is never changed.
- **The tabs never disappear.** They used to vanish on the shelf, so the app opened on a screen with
  no Journal, Calendar or Plans under it. They stay now: Journal is the shelf itself, and picking
  Calendar or Plans there opens them in the journal you were last in.
- **The shelf can write.** The + that sits above the tabs is on the shelf too, opening today's entry
  in that same journal - starting a book is still the card at the top, but writing is never hidden
  behind it.

## 1.6.0 — plans: a time, a few days away, or every year

### Added
- **Plans live beside the entries.** A journal keeps what is coming as well as what happened: a
  dinner with a time on it, a trip that runs from one day into the next, and a birthday that comes
  round every year. A **Plans** tab sits beside Journal and Calendar, and the top of the timeline
  shows what is on today as soon as the book opens.
- **A plan is a day with things in it, not a slot.** *New plan* asks for a title and then **Event**
  or **Birthday**. An event takes a day, optional **From** and **To** times, a **Last day** when it
  runs over several days, and a note. A birthday takes the day it falls on and repeats every year:
  it is drawn with a cake and ordered by when it next comes round.
- **The day sheet plans too.** Open any day and the plans for it sit under the date, with
  **＋ Plan something for this day** right there, so a plan can be added without leaving the entry
  being written. Tapping a plan opens it to change or delete, and Delete asks once before it goes.
- **The calendar marks planned days.** A day with an entry is still filled in; a day with a plan now
  carries a dot — in the tan of the app on an empty day, in white inside a filled one.
- **Plans travel with the book.** They are kept in the journal's own `journal.json`, beside the name,
  so the backup and **Move to a new device** already carry every plan and a restore puts the calendar
  back on the new phone with nothing else to do. A plan whose date is unreadable is skipped instead
  of drawn as a broken row, so a hand-edited file cannot stop the book from opening.
- **Check out the other apps.** The bottom of the shelf lists FamTM, My Hub, SideCut and Compass EDC,
  one line each, and a tap opens that app's page. The addresses live in the app rather than in the
  page, for the same reason the tip links do: a screen that arrives over the air can list the other
  apps, but should not be able to choose where a tap goes.

### Changed
- **The ✚ button belongs to writing, not planning.** It is hidden on the Plans tab, which has its
  own **New plan** card, and stays hidden inside a day as before.

## 1.5.0 — it opens on your journals, and the timeline shows them again

### Added
- **A shelf to open on.** UJournal used to open straight into the timeline of one book. It opens on
  your journals now: a **Start a new journal** card at the top, then the three you were last in —
  each with how many entries it holds and the day it was last written in — and **All N journals**
  when there are more than three. A book opens on its own name in the top bar, with ‹ beside it to
  come back to the shelf.
- **More than one journal.** A journal is a book: its own name, its own timeline, its own calendar,
  its own entries and attachments. They live as `journals/<id>/` with a small `journal.json` for the
  name, so nothing is locked in a database and a folder copy is still a copy of everything.
- **Your existing journal becomes the first book.** The folder 1.3 wrote — `filesDir/journal` — is
  moved into that shape once, on the first launch after this update, named *My Journal*. No entry
  moves to a different day and nothing is left behind.

### Fixed
- **The timeline drew NaN over its cards.** `Bridge.entries()` was putting the JSON *text* of each
  entry into the array instead of the object, so the page received an array of strings: `date` was
  undefined, the year and month headings read **NaN** and **UNDEFINED**, and every entry became an
  *Untitled* card with no body. It hands over the objects now, which is what those cards were
  always meant to be given.
- **The shelf keeps the journal's own controls to itself.** The ＋ button and the Journal / Calendar
  tabs belong to a book, not to the list of them, so they are not on the shelf.

### Changed
- **A backup carries the whole shelf.** The one file from 1.4 now holds every journal: each book's
  `journal.json`, then every day and every attachment in it. Restoring it puts the whole shelf back
  on the new phone.

## 1.4.0 — the journal travels in one file

### Added
- **Every entry and attachment in one file, for a new phone.** A new ⋯ button in the top bar opens
  **Move to a new device**: *Save a backup* writes one `.zip` holding every day's `entry.json` and
  everything attached to it, and *Restore a backup* reads one back on the other phone. The file is
  written through the phone's own Save dialog, so it goes wherever you point it — Downloads, a
  memory card, a cloud folder that syncs — and nothing is uploaded anywhere.
- **The file says what it is.** `ujournal-backup.json` sits at the top of the archive with the app's
  name, the version that wrote it, the date, and how many days and files it holds, so a zip that is
  not a UJournal backup is refused instead of half-restored.

### Changed
- **Restore replaces, and says so.** The sheet warns that restoring replaces every entry in this
  journal, and the button arms on the first tap (*Replace this journal?*) before it opens the
  picker. When the restore finishes the page reloads from disk, so the timeline shows what arrived
  and the calendar fills in the days that came with it.
- **A restore is all-or-nothing.** The archive is unpacked into a folder of its own and only swapped
  in once every file is out and named for a real date; an archive that fails partway leaves the
  journal exactly as it was. A name that would land outside the journal's folder — a path of its
  own, or `..` — is refused, and the whole read is capped, so a wrong file cannot fill the phone.

### Fixed
- **Closing the journal no longer relies on the page being quick.** `onPause` asks the page to flush
  what was typed, and the page now answers: `window.journalFlush` is the same save the half-second
  timer and the blur already call, so a note typed in the last moment before the screen goes away
  is on disk either way.

## 1.3.0 — the journal is a page now, so it updates without an installer

### Changed
- **UJournal draws a page instead of building its screen in Compose.** The timeline, the calendar,
  the day editor, the attachment tiles, the tip jar and the update sheet are `assets/index.html`,
  the same shape SideCut, MeasureT, My Hub and FamTM have. What stays native is the part a page
  cannot do on Android: reading and writing the entries, the pickers and both cameras, the
  microphone recorder, opening an attachment, the tip links, and the update itself. The page
  reaches them through one bridge, which exposes nothing else.
- **A screen update now arrives over the air.** On launch the journal reads `updates.json` from the
  newest release; when it names a newer page, that page is fetched, checked, written into the app's
  own storage and loaded in place. No APK, no browser, no installer prompt — and **Update now** is
  one tap, which is what an update should have felt like all along.
- **The APK is the shell, and only changes when the shell does.** A release that only touched the
  screen costs nothing to install, because there is nothing to install; a release that changed the
  bridge still offers the APK, and only to a copy that was not installed by Play.
- **A copy installed from Google Play keeps the screen updates.** 1.2.5 made a Play copy skip the
  check entirely; it now skips only the APK, so Play handles the build while the screen keeps
  arriving on its own.
- **Nothing about your entries moved.** They are the same `journal/YYYY-MM-DD/entry.json` files with
  their attachments beside them, read and written by the same code — the page only asks it
  questions. A backup is still a folder copy, and uninstalling still deletes it.
- **The build lost four libraries.** Compose, activity-compose, the Material3 and foundation
  artifacts, and Coil are all gone: what is left is the Android framework plus core-ktx, for the
  FileProvider that hands an attachment to the app that opens it.

### Fixed
- **A bad page cannot leave you with a blank journal.** A download without the `ujournal-page`
  marker or without the version the release promised is refused; a page that loads but never
  reports that it drew is deleted and the bundled copy is loaded; a newly installed APK deletes any
  page stored before it; and the file is replaced by a rename, so a half-written download is never
  served. The worst an update can do is put back the screen the APK shipped with.
- **The editor, the timeline and the calendar still sit clear of the status bar and the keyboard.**
  Targeting API 36 means edge-to-edge with no opt-out, so the WebView itself is padded by the
  system bars and the IME rather than being drawn under them.
- **Text you type is saved by the page itself**, half a second after you stop typing and when you
  leave the day, so closing the journal no longer depends on an editor being disposed.

### Added
- **The release manifest carries the screen.** `updates.json` now has `page`, `page_size`,
  `page_sha256` and a `page_url` pinned to the release tag, so an update is always the page that
  release shipped rather than whatever the branch says later.
- **`release.yml` checks the page before publishing**: the tag, `versionName` and `JOURNAL_PAGE` all
  have to agree, the marker has to be present, and the bundle has to contain the page.

## 1.2.5 — target Android 16, and a Play copy updates through Play

### Changed
- **The journal now targets Android 16 (API 36).** Google Play has refused an upload that targets
  less since 31 August 2026, so `compileSdk` and `targetSdk` are both 36. That needs a newer Android
  Gradle Plugin — 8.10.1, with Gradle 8.11.1, both pinned in CI.
- **A copy installed from Google Play updates through Play.** `Updater.fromPlay()` asks the phone
  which app installed this copy; when the answer is the Play Store, the journal does not ask GitHub
  at all and never offers an APK — Play is what installs that copy's updates. A sideloaded copy
  keeps the GitHub check exactly as it was.

### Added
- **A Play-ready step in `release.yml`.** A release now stops before publishing unless `targetSdk`
  is 36, `compileSdk` is 36, and the manifest asks for no `REQUEST_INSTALL_PACKAGES`.
- **`PLAY_STORE.md`** — what to upload, the listing copy, the graphics still to supply by hand, and
  the store declarations the journal needs for the microphone.

### Fixed
- **The day editor no longer runs under the status bar or the keyboard on Android 15 and 16.**
  Target 36 means edge-to-edge is enforced; the editor pads itself for the system bars and the
  keyboard, and the timeline and calendar already sit inside a `Scaffold` that does the same.

## 1.2.4 — the update no longer installs itself, so Play Protect stops calling it harmful

### Fixed
- **Play Protect read UJournal as harmful, because the journal was behaving the way a dropper
  does.** It downloaded the release APK into its own cache and handed it to Android's installer,
  which is what `REQUEST_INSTALL_PACKAGES` is for. A sideloaded app that fetches code over the
  network and then asks to install it is precisely the shape Play Protect blocks, and a journal
  that also asks for the microphone looked worse. The permission, the download and the hand-off are
  all gone: tapping Update opens the release page in the browser, the APK downloads there, and the
  phone's own installer installs it from outside the app.
- The dialog no longer promises an install the app does not perform — it says where the file goes.

### Changed
- The check itself is unchanged. It still reads the manifest published with the release, compares
  the version with the build on the phone and shows the notes before anything downloads.

## 1.2.3 — an update that says what changed

### Fixed
- 1.2.2 shipped a manifest with no notes in it at all: the extractor treated the `### Fixed`
  subheading as the end of the entry, so it never reached a bullet. Subheadings are skipped now and
  a wrapped line joins the bullet it belongs to, so the manifest carries whole sentences — six of
  them for this release.
- A release **fails** if it finds no note for its version, instead of publishing an update that
  announces nothing.

## 1.2.2 — the notes that arrive with the update are whole sentences

### Fixed
- A note here wraps over several lines, and the manifest kept only the first of them, so the update
  would have announced itself with half a sentence. The continuation lines are joined back onto the
  bullet they belong to, and the markdown emphasis is dropped.

## 1.2.1 — the update is published the way the other apps publish it

### Changed
- **A manifest travels with the release.** `updates.json` — version, file name, size, notes — is
  written by the release job and attached beside the APK and AAB, exactly as SideCut publishes
  `ota/updates.json`, MeasureT publishes `updates.json` and FamTM publishes its page. The app reads
  that one fixed address (`releases/latest/download/updates.json`) and takes both the version to
  compare and the notes to show from it, so the changelog comes with the build instead of being
  reconstructed from an API response. The API and the releases feed remain as fallbacks for a
  release that predates the manifest.

### Fixed
- `versionName` is read by the release job for its tag check, so the manifest can no longer
  advertise a version the APK does not carry.

## 2026-11-03 — updates that install

### Fixed
- **A release could not be installed over a build.** `versionCode` came from the workflow's run
  number, so a build from a later run carried a higher code than the release cut before it, and
  Android rejects a lower code as a downgrade: the download finished, the installer opened, and
  nothing changed. The code is now computed from the version in `build.gradle.kts` — 1.2.4 is
  10204 — so every release installs over what came before it.
- **A check could fail without saying anything.** The request to `api.github.com` carried no
  `User-Agent`, which GitHub answers with 403, and the anonymous allowance is per address — a phone
  on a carrier shares one with everything behind that gateway. Requests now identify the app.
- A download is checked to be a zip, of a plausible size, before the installer is handed it; an
  error page saved as `.apk` used to surface as "there was a problem parsing the package". The
  connection has timeouts now instead of hanging, and a failed check leaves a line in logcat.
- The debug APK is no longer as eligible as the release one: it is only a fallback, so a debug
  asset can never install over a release build.

### Changed
- `build.yml` and `release.yml` take the version from `build.gradle.kts` rather than from the run
  number, and a release fails if its tag disagrees with the version the APK carries.
- Build artifacts are named `UJournal-<version>.apk` and `.aab`, flat in one folder, beside the same
  two debug files instead of inside Gradle's `apk/debug` and `bundle/release` tree.

## 2026-11-03 — a way to say thank you, and an AAB beside the APK

### Added
- **Support UJournal.** A quiet card under the last entry (and under the empty state of a new
  journal) opens five amounts — $2, $5, $10, $25, $50 — paid through the same Stripe Payment Links
  SideCut's Donate tab uses. Stripe takes the payment on its own page; nothing unlocks, because the
  journal is the same either way. There is no key in the app: a Payment Link is a public URL.
- Every build now publishes an **`.aab`** as well as the APK — debug and release both — and a
  release attaches both, so Play Console gets exactly the build a phone installs by hand.

### Changed
- `build.yml` and `release.yml` now fail if `bundleRelease` produced no `app-release.aab`, not only
  if the APK came out unsigned. AGP writes an unsigned artifact without complaining, and Play only
  says so later.

## 2026-10-30 — one entry per day, kept as plain files

### Added
- **Attachments**: photos and video from the photo picker, audio from the microphone, any file, and
  the camera for a photo or a clip — each stored beside the entry that owns it.
- **Calendar**: a month grid where a day with an entry is filled in.
- **OTA updates**: the app checks the newest GitHub Release on this repository, offers what changed,
  downloads the APK and hands it to the installer.

### Changed
- The timeline groups entries by year and month, and a card shows the first photo or video as a
  thumbnail instead of a row of file names.

## 2026-10-29 — the first UJournal

### Added
- One entry per day, written in a paper-toned editor: a title, a body, and the date it belongs to.
- Entries live in the app's own storage as `journal/YYYY-MM-DD/entry.json`, so a backup is a folder
  copy and nothing is locked in a database.
