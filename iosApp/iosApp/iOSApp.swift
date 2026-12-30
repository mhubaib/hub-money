import SwiftUI
import Shared

/*
 Catatan Setup iOS (lakukan di macOS + Xcode setelah menambahkan SPM packages):
 1. Tambahkan Swift Packages: firebase-ios-sdk (FirebaseAuth, FirebaseFirestore, FirebaseMessaging) & GoogleSignIn-iOS.
 2. Letakkan GoogleService-Info.plist ke iosApp/iosApp/.
 3. Tambahkan URL Scheme REVERSED_CLIENT_ID dari GoogleService-Info.plist ke Info.plist.
 4. Aktifkan Push Notifications & Background Modes (Remote notifications) + upload APNs key ke Firebase Console.
 5. Uncomment inisialisasi FirebaseApp.configure() dan GIDSignIn handler di bawah ini.
*/

@main
struct iOSApp: App {
    init() {
        // FirebaseApp.configure()
        // KMPNotifier initializer dipanggil di main thread pada saat launch iOS.
    }

    var body: some Scene {
        WindowGroup {
            ContentView()
                // .onOpenURL { url in
                //     GIDSignIn.sharedInstance.handle(url)
                // }
        }
    }
}
