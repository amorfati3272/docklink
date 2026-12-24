import SwiftUI
import Foundation

@main
struct DockLinkApp: App {
    var body: some Scene { WindowGroup { Remote() } }
}

struct Snapshot: Decodable {
    struct Dock: Decodable { let batteryPct: Int?; let clients: Int }
    struct ADB: Decodable { let state: String; let model: String? }
    let dock: Dock
    let adb: ADB
}

final class NoRedirect: NSObject, URLSessionTaskDelegate {
    func urlSession(_ session: URLSession, task: URLSessionTask,
                    willPerformHTTPRedirection response: HTTPURLResponse,
                    newRequest request: URLRequest,
                    completionHandler: @escaping (URLRequest?) -> Void) {
        completionHandler(nil)
    }
}

@MainActor
final class Hub: ObservableObject {
    @Published var address = ""
    @Published var token = ""
    @Published var status: Snapshot?
    @Published var busy = false
    @Published var message = ""
    private let session = URLSession(configuration: .ephemeral, delegate: NoRedirect(), delegateQueue: nil)

    func send(_ path: String = "status", _ payload: [String: Any]? = nil) {
        guard !busy else { return }
        let raw = address.trimmingCharacters(in: .whitespacesAndNewlines)
        let secret = token.trimmingCharacters(in: .whitespacesAndNewlines)
        guard let parts = URLComponents(string: raw), let host = parts.host,
              !host.isEmpty, parts.user == nil, parts.password == nil,
              parts.query == nil, parts.fragment == nil, ["","/"].contains(parts.path),
              let url = parts.url, !secret.isEmpty else {
            message = "Enter the Web Hub URL and token."
            return
        }
        let ip = host.split(separator: ".", omittingEmptySubsequences: false).compactMap { UInt8($0) }
        let local = ip.count == 4 && host == ip.map({ String($0) }).joined(separator: ".") &&
            (ip[0] == 10 || (ip[0] == 192 && ip[1] == 168) ||
             (ip[0] == 172 && (16...31).contains(ip[1])))
        guard parts.scheme == "https" || (parts.scheme == "http" && local) else {
            message = "Use HTTPS or a private IPv4 address on trusted Wi-Fi."
            return
        }
        var request = URLRequest(url: url.appendingPathComponent("api/" + path),
                                 cachePolicy: .reloadIgnoringLocalCacheData, timeoutInterval: 8)
        request.setValue("Bearer " + secret, forHTTPHeaderField: "Authorization")
        if let payload = payload {
            request.httpMethod = "POST"
            request.setValue("application/json", forHTTPHeaderField: "Content-Type")
            request.httpBody = try? JSONSerialization.data(withJSONObject: payload)
        }
        busy = true
        message = "Contacting DockLink…"
        Task {
            defer { busy = false }
            do {
                let (data,response) = try await session.data(for: request)
                guard let http = response as? HTTPURLResponse, http.statusCode == 200 else {
                    let code = (response as? HTTPURLResponse)?.statusCode ?? 0
                    status = nil
                    message = [401,403].contains(code) ? "Check the Web Hub token." : "Web Hub error · HTTP \(code)"
                    return
                }
                if path == "status" {
                    status = try JSONDecoder().decode(Snapshot.self, from: data)
                    message = "Updated at " + Date().formatted(date: .omitted, time: .standard)
                } else {
                    let reply = try JSONDecoder().decode([String: Bool].self, from: data)
                    message = reply["ok"] == true ? "Accepted by Web Hub" : "Command declined"
                }
            } catch {
                status = nil
                message = error.localizedDescription
            }
        }
    }
}

struct Remote: View {
    @StateObject private var hub = Hub()
    @State private var draft = ""
    let keys = [("Home",3),("Back",4),("Apps",187),("Previous",88),("Play / Pause",85),
                ("Next",87),("Vol −",25),("Mute",164),("Vol +",24),("Delete",67),("Enter",66)]
    var body: some View {
        NavigationView {
            Form {
                Section("Web Hub") {
                    if let snapshot = hub.status {
                        Text(hub.address).font(.caption)
                        HStack {
                            Button("Refresh") { hub.send() }
                            Spacer()
                            Button("Disconnect", role: .destructive) {
                                hub.status = nil
                                hub.token = ""
                                draft = ""
                                hub.message = ""
                            }
                        }.buttonStyle(.borderless)
                        Label("ADB · " + snapshot.adb.state, systemImage: "display")
                        if let model = snapshot.adb.model { Text(model) }
                        if let battery = snapshot.dock.batteryPct, battery >= 0 {
                            Label("Dock · \(battery)%", systemImage: "battery.75")
                        }
                    } else {
                        TextField("http://192.168.1.10:8080", text: $hub.address)
                            .keyboardType(.URL).textInputAutocapitalization(.never).disableAutocorrection(true)
                        SecureField("Web Hub Access PIN", text: $hub.token)
                        Text("HTTP sends the token and controls unencrypted. Use only on trusted Wi-Fi.")
                            .font(.footnote).foregroundColor(.secondary)
                        Button("Connect") { hub.send() }
                    }
                    if hub.busy { ProgressView() }
                    if !hub.message.isEmpty { Text(hub.message).font(.footnote) }
                }
                if hub.status != nil {
                    Section("Control") {
                        LazyVGrid(columns: [GridItem(.adaptive(minimum: 94))], spacing: 10) {
                            ForEach(keys.indices, id: \.self) { i in
                                Button { hub.send("input/key", ["keyCode": keys[i].1]) } label: {
                                    Text(keys[i].0).frame(maxWidth: .infinity, minHeight: 44)
                                }.buttonStyle(.bordered)
                            }
                        }
                    }
                    Section("Keyboard") {
                        TextField("Text to send", text: $draft)
                        Button("Send text") { hub.send("input/text", ["text": draft]) }
                            .disabled(draft.isEmpty || draft.utf16.count > 240)
                        Text("\(draft.utf16.count) / 240").font(.caption)
                    }
                }
            }.disabled(hub.busy).navigationTitle("DockLink")
        }.navigationViewStyle(.stack).tint(.teal)
    }
}
