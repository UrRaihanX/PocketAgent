# PocketAgent

নিজের জন্য ছোট Android app। Termux-এর ভিতরের terminal একটা window-তে দেখায়, যাতে ফোনে OpenCode আর Antigravity CLI চালানো যায়। কোড এক ফাইলে (`MainActivity.kt`), তৃতীয় পক্ষের library নাই।

## এটা কী করে, কী করে না

- Termux-কে বলে `ttyd` চালু করতে। `ttyd` শুধু `127.0.0.1`-এ শোনে, random password দিয়ে।
- WebView সেই terminal দেখায়। অন্য কোনো ঠিকানা খুলতে দেয় না।
- terminal-এর ভিতরে `tmux` চলে, তাই app বন্ধ করলেও session থাকে।
- নিচে Esc, Tab, Ctrl+C, তীর চিহ্নের বোতাম আছে।
- agent ইনস্টল করে না, API key ধরে না, তোমার ফাইল পড়ে না।

## পারমিশন (মাত্র দুইটা)

- `INTERNET`: শুধু `127.0.0.1`-এর সাথে কথা বলার জন্য লাগে। Android loopback-এও এটা চায়।
- `com.termux.permission.RUN_COMMAND`: Termux-কে command পাঠানোর জন্য।

## ইনস্টল (সবটা ফোন থেকেই)

1. এই repo GitHub-এ push করো। Actions নিজে APK বানাবে (`.github/workflows/build.yml`)।
2. Repo-র **Releases → latest** থেকে `PocketAgent.apk` নামাও।
3. Termux ইনস্টল করো **F-Droid** বা Termux-এর **official GitHub release** থেকে। Play Store-এরটা পুরনো।
4. Termux-এ `termux/setup.sh` চালাও (আগে পড়ে নাও, ছোট):
   ```
   bash setup.sh
   ```
5. APK ইনস্টল করো, খোলো, Termux-এর permission দাও।

আপডেটের সময় আগে পুরনো app uninstall করো। প্রতিটা build নতুন debug key দিয়ে sign হয়।

## OpenCode ও Antigravity ইনস্টল (terminal-এর ভিতরে)

আমি এগুলো Termux-এ চালিয়ে যাচাই করিনি। নিচেরটা সব unverified।

- **Antigravity CLI**: Google-এর official installer `https://antigravity.google/cli/install.sh`। একটা community post বলছে এতে এখন Android native binary আছে। আগে script-টা `curl` দিয়ে নামিয়ে পড়ো, তারপর চালাও। `curl | bash` সরাসরি নয়।
- **OpenCode**: Termux-এ চলবে কিনা নিশ্চিত না। অনেক binary glibc চায়, Termux bionic। আগে official docs দেখো। community "all-in-one" installer script চালিও না, ওখানেই malware-ঝুঁকি।

## নিরাপত্তা নোট

- `allow-external-apps = true` মানে `RUN_COMMAND` permission আছে এমন যেকোনো app Termux-এ command চালাতে পারে। শুধু PocketAgent-কে দাও।
- password process arguments-এ থাকে। শুধু Termux-এর ভিতরের process দেখতে পায়।
- project-এ `git commit` করে তারপর agent চালাও। `/sdcard` বা ফোনের root storage-এ agent চালিও না।
- অ্যাকশন (`actions/checkout@v4` ইত্যাদি) tag দিয়ে ধরা। বেশি সতর্ক হলে commit SHA দিয়ে pin করো।

## অবস্থা

এই কোড আমি কম্পাইল বা ফোনে চালাইনি। প্রথম build ব্যর্থ হলে Actions log পাঠাও।
