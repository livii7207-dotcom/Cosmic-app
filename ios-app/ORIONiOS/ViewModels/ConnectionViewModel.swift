import Foundation

@MainActor
final class ConnectionViewModel: ObservableObject {
    @Published var isConnected = false
    @Published var adapterName = "No adapter connected"

    func toggleConnection() {
        isConnected.toggle()
        adapterName = isConnected ? "BLE OBD2 Adapter (Mock)" : "No adapter connected"
    }
}

