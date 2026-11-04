# UI features: job rows, package web addresses, Recent menu, Back / Forward

Read before changing one of these.

- `JobTracker` — one row in the install queue panel, which shows all background work (installs, uninstalls, loading the database, "Check for installed maps"); there are no progress popups: `setProgress` (0..100 or `UNKNOWN_PROGRESS`, shown as a busy bar), `finish`; call it on the EDT
- `PackageUrls` — a package's web page and screenshot address on Quaddicted, by its SHA-256 under the addresses in the settings (null without a SHA-256); `QuakeInjector`'s `CommandRouter` opens the page and shows an error if the setting makes no valid address
- `RecentPackages` — the ids of the packages installed or played most recently, newest first, at most `MAX_SIZE` (10). A successful install of the package the user picked (not a prerequisite installed along with it) and a started engine (`PackageLauncher`) move it to the top; an uninstall takes it off. Kept in the settings (`recentPackages`, comma-separated) through `RecentPackages.boundTo`, which are written when the app closes. Shown in the Recent menu (`gui.RecentMenu`, next to File) through `guimodel.RecentPackagesViewModel`, which leaves out ids not in the loaded package list and numbers the items 1-9, 0; clicking one selects it in the table (`QuakeInjectorView.showPackage`, clearing the filter if it hides the package)
- Back / Forward history (in `guimodel.PackageHistoryViewModel`, this session only, at most `MAX_SIZE` (100) entries): works like a web browser. A selected package is recorded once it stayed selected for a second (`gui.HistoryNavigation`'s timer calls `settle`), so rows passed with the arrow keys are not; Back/Forward record a pending package first, and a new package drops the Forward entries. Ids not in the loaded list are skipped. The buttons left of the filter (Refresh next to them reloads the database), Alt+Left/Right and the mouse side buttons (4/5) go through `QuakeInjectorView.showPackage`; the buttons are disabled when there is nothing to go to

## Tests

- Package web addresses: `PackageUrlsTest` (web page and screenshot by SHA-256, escaping, invalid settings); `DownloadTest` (escaping for downloads)
- Back / Forward history: `PackageHistoryViewModelTest` (browser-like moves, settling, Forward dropped, missing packages, size limit)
- Recent packages: `RecentPackagesTest` (order, size limit, settings value), `PackageLauncherTest` (playing; the engine is the test's own java executable), `RecentPackagesViewModelTest` (the menu's items, updates, `PackageListViewModel.rowIndexOf`), plus cases in `PackageInstallUninstallServiceTest`
