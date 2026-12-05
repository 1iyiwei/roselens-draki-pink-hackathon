# Notes

## [Sharing Android phone screen to MacBook](https://share.google/aimode/NZvZ5MFhSBaO2ubo4)

### Mirror and Control with scrcpy (Free)

Users on [Reddit r/macapps](https://www.reddit.com/r/macapps/comments/vap6et/mirror_android_phone_screen_on_macos/) agree that **scrcpy** is a reliable way to mirror Android to macOS with low latency and mouse/keyboard control. One user on [Level1Techs Forums](https://forum.level1techs.com/t/easy-way-to-mirror-android-to-my-mac-screen/249862) also recommends it for Apple Silicon Macs over USB or Wi-Fi.

-   **Enable USB debugging on Android:** Go to **Settings > About phone** and tap **Build number** seven times to unlock **Developer options**. Open **Developer options** and turn on **USB debugging**. 

-   **Install scrcpy on Mac:**

    Open **Terminal** and install Homebrew (if not already installed), then run `brew install scrcpy`.


-   **Connect and start mirroring:** Plug your Android into your Mac via USB, allow the debugging prompt on your phone, and run `scrcpy` in Terminal. To switch to wireless over the same Wi-Fi network, run `scrcpy --tcpip` and unplug the cable.
