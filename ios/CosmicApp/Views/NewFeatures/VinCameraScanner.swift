import AVFoundation
import SwiftUI
import UIKit
import Vision

// Camera VIN scanner: barcode first, OCR fallback.
//
// Windshield first: most people go to the VIN plate at the base of
// the windshield (driver's side), so that is what the guidance
// asks for; the door-jamb barcode (Code 39) — or a QR / Data
// Matrix code carrying the VIN — is the alternative. A
// check-digit-valid read
// captures instantly with haptic + visual success feedback, like a
// barcode scanner: point, capture, done — VinScanView then saves it
// into the buyer's report with zero taps. When no barcode is
// readable, Vision text recognition reads the printed VIN through
// the same extraction logic as Android (VinValidator.extractVin /
// bestCandidate), with a live "Camera sees:" status bar so a failing
// scan is never silent. Manual entry stays as the fallback in
// VinScanView. Everything runs on-device; no image leaves the phone.

final class VinCameraController: NSObject, ObservableObject {
    enum AccessState: Equatable {
        case notDetermined
        case authorized
        case denied
        case unavailable(String)
    }

    @Published private(set) var accessState: AccessState = .notDetermined
    /// Captured VIN (barcode or clean OCR read). No extra confirmation.
    @Published private(set) var foundVin: String? = nil
    /// Fuzzy OCR candidate awaiting the user's confirmation.
    @Published private(set) var candidate: VinValidator.Candidate? = nil
    /// Raw text the camera most recently read, shown live.
    @Published private(set) var lastSeenText: String = ""
    @Published private(set) var liveHint: String = "Point at the VIN plate at the base of the windshield — or the door-jamb barcode"
    @Published private(set) var torchOn: Bool = false
    @Published private(set) var hasTorch: Bool = false

    let session = AVCaptureSession()
    weak var previewLayer: AVCaptureVideoPreviewLayer?

    private let sessionQueue = DispatchQueue(label: "cosmic.vin-camera.session")
    private var device: AVCaptureDevice?
    private var configured = false
    private var lastProcessTime: TimeInterval = 0
    private(set) var currentZoom: CGFloat = 1

    // Touched from both the main queue (UI actions) and the session
    // queue (frame processing), so guard with a lock.
    private let stateLock = NSLock()
    private var capturedFlag = false
    private var dismissedCandidateVin: String = ""
    private var dismissedCandidateAt: Date = .distantPast

    override init() {
        super.init()
        switch AVCaptureDevice.authorizationStatus(for: .video) {
        case .authorized: accessState = .authorized
        case .denied, .restricted: accessState = .denied
        default: accessState = .notDetermined
        }
    }

    // MARK: - Lifecycle

    func start() {
        switch AVCaptureDevice.authorizationStatus(for: .video) {
        case .authorized:
            accessState = .authorized
            sessionQueue.async { [weak self] in
                guard let self else { return }
                if !self.configured { self.configureSession() }
                if self.configured && !self.session.isRunning {
                    self.session.startRunning()
                }
            }
        case .notDetermined:
            AVCaptureDevice.requestAccess(for: .video) { [weak self] granted in
                DispatchQueue.main.async {
                    guard let self else { return }
                    if granted {
                        self.accessState = .authorized
                        self.start()
                    } else {
                        self.accessState = .denied
                    }
                }
            }
        default:
            accessState = .denied
        }
    }

    func stop() {
        setTorch(on: false)
        sessionQueue.async { [weak self] in
            guard let self, self.session.isRunning else { return }
            self.session.stopRunning()
        }
    }

    private func configureSession() {
        session.beginConfiguration()
        // High-resolution frames: low-res analysis starves OCR and
        // barcode reads even when the preview looks sharp.
        if session.canSetSessionPreset(.hd1920x1080) {
            session.sessionPreset = .hd1920x1080
        } else if session.canSetSessionPreset(.high) {
            session.sessionPreset = .high
        }

        let discovery = AVCaptureDevice.DiscoverySession(
            deviceTypes: [.builtInWideAngleCamera],
            mediaType: .video,
            position: .back
        )
        guard let camera = discovery.devices.first,
              let input = try? AVCaptureDeviceInput(device: camera),
              session.canAddInput(input) else {
            session.commitConfiguration()
            setAccessState(.unavailable("No back camera is available on this device. Type the VIN in below instead."))
            return
        }
        session.addInput(input)
        device = camera

        let output = AVCaptureVideoDataOutput()
        output.videoSettings = [
            kCVPixelBufferPixelFormatTypeKey as String: kCVPixelFormatType_32BGRA
        ]
        output.alwaysDiscardsLateVideoFrames = true
        output.setSampleBufferDelegate(self, queue: sessionQueue)
        guard session.canAddOutput(output) else {
            session.commitConfiguration()
            setAccessState(.unavailable("The camera couldn't be started. Type the VIN in below instead."))
            return
        }
        session.addOutput(output)
        session.commitConfiguration()
        configured = true

        let torchAvailable = camera.hasTorch && camera.isTorchAvailable
        DispatchQueue.main.async { [weak self] in
            self?.hasTorch = torchAvailable
        }
    }

    private func setAccessState(_ state: AccessState) {
        DispatchQueue.main.async { [weak self] in
            self?.accessState = state
        }
    }

    // MARK: - User actions

    func scanAgain() {
        stateLock.lock()
        capturedFlag = false
        dismissedCandidateVin = ""
        stateLock.unlock()
        foundVin = nil
        candidate = nil
        lastSeenText = ""
        liveHint = "Point at the VIN plate at the base of the windshield — or the door-jamb barcode"
        start()
    }

    func confirmCandidate() {
        guard let candidate else { return }
        capture(candidate.vin)
    }

    func dismissCandidate() {
        if let candidate {
            stateLock.lock()
            dismissedCandidateVin = candidate.vin
            dismissedCandidateAt = Date()
            stateLock.unlock()
        }
        candidate = nil
        liveHint = "Point at the VIN plate at the base of the windshield — or the door-jamb barcode"
    }

    func toggleTorch() {
        setTorch(on: !torchOn)
    }

    private func setTorch(on: Bool) {
        guard let device, device.hasTorch else { return }
        sessionQueue.async { [weak self] in
            guard let self else { return }
            do {
                try device.lockForConfiguration()
                device.torchMode = on ? .on : .off
                device.unlockForConfiguration()
                DispatchQueue.main.async { self.torchOn = on }
            } catch {
                // Torch is a nice-to-have; scanning continues without it.
            }
        }
    }

    func focus(atLayerPoint point: CGPoint) {
        guard let device, let previewLayer else { return }
        let devicePoint = previewLayer.captureDevicePointConverted(fromLayerPoint: point)
        sessionQueue.async {
            do {
                try device.lockForConfiguration()
                if device.isFocusPointOfInterestSupported {
                    device.focusPointOfInterest = devicePoint
                    device.focusMode = .autoFocus
                }
                if device.isExposurePointOfInterestSupported {
                    device.exposurePointOfInterest = devicePoint
                    device.exposureMode = .autoExpose
                }
                device.unlockForConfiguration()
            } catch {
                // Focus stays automatic if the device refuses.
            }
        }
    }

    func setZoom(_ factor: CGFloat) {
        guard let device else { return }
        let maxZoom = min(device.activeFormat.videoMaxZoomFactor, 8)
        let clamped = max(1, min(factor, maxZoom))
        currentZoom = clamped
        sessionQueue.async {
            do {
                try device.lockForConfiguration()
                device.videoZoomFactor = clamped
                device.unlockForConfiguration()
            } catch {
                // Zoom stays where it was if the device refuses.
            }
        }
    }

    // MARK: - Capture result handling (main queue)

    private func capture(_ vin: String) {
        stateLock.lock()
        if capturedFlag {
            stateLock.unlock()
            return
        }
        capturedFlag = true
        stateLock.unlock()

        DispatchQueue.main.async { [weak self] in
            guard let self, self.foundVin == nil else { return }
            self.foundVin = vin
            self.candidate = nil
            self.liveHint = ""
            UINotificationFeedbackGenerator().notificationOccurred(.success)
        }
    }

    private func applyScanResult(
        candidate newCandidate: VinValidator.Candidate?,
        sawText: Bool,
        seenText: String
    ) {
        DispatchQueue.main.async { [weak self] in
            guard let self, self.foundVin == nil else { return }
            let snippet = seenText
                .components(separatedBy: .whitespacesAndNewlines)
                .filter { !$0.isEmpty }
                .joined(separator: " ")
            self.lastSeenText = String(snippet.prefix(120))

            // Candidate stickiness: frames arrive ~2x/second and most
            // yield no candidate, so overwriting unconditionally made
            // the confirmation card flicker before it could be tapped.
            // Keep the shown candidate until a better one (check digit
            // matches) replaces it or the user dismisses it; a
            // dismissed candidate stays suppressed for 15 seconds.
            self.stateLock.lock()
            let dismissedRecently = newCandidate != nil
                && newCandidate?.vin == self.dismissedCandidateVin
                && Date().timeIntervalSince(self.dismissedCandidateAt) < 15
            self.stateLock.unlock()

            let effective: VinValidator.Candidate?
            if let newCandidate, !dismissedRecently {
                if let shown = self.candidate {
                    if newCandidate.vin == shown.vin
                        || (newCandidate.checkDigitOk && !shown.checkDigitOk) {
                        effective = newCandidate
                    } else {
                        effective = nil
                    }
                } else {
                    effective = newCandidate
                }
            } else {
                effective = nil
            }
            if let effective {
                self.candidate = effective
            }

            if self.candidate != nil {
                self.liveHint = ""
            } else if sawText {
                self.liveHint = "I can see text but can't read it yet — hold steady, move closer, and keep the VIN inside the frame."
            } else {
                self.liveHint = "Point at the VIN plate at the base of the windshield — or the door-jamb barcode"
            }
        }
    }
}

// MARK: - Frame processing (session queue)

extension VinCameraController: AVCaptureVideoDataOutputSampleBufferDelegate {
    func captureOutput(
        _ output: AVCaptureOutput,
        didOutput sampleBuffer: CMSampleBuffer,
        from connection: AVCaptureConnection
    ) {
        stateLock.lock()
        let alreadyCaptured = capturedFlag
        stateLock.unlock()
        guard !alreadyCaptured else { return }

        // ~2 frames/second is plenty for barcode + OCR and keeps the
        // phone cool; late frames are discarded by the output anyway.
        let now = CACurrentMediaTime()
        guard now - lastProcessTime >= 0.5 else { return }
        lastProcessTime = now

        guard let pixelBuffer = CMSampleBufferGetImageBuffer(sampleBuffer) else { return }

        // Barcode first: Code 39 is the standard door-jamb VIN
        // barcode; QR and Data Matrix codes can also carry a VIN.
        let barcodeRequest = VNDetectBarcodesRequest()
        barcodeRequest.symbologies = [
            .code39, .code39Checksum, .code39FullASCII,
            .code128, .qr, .dataMatrix, .pdf417, .aztec,
        ]
        let textRequest = VNRecognizeTextRequest()
        textRequest.recognitionLevel = .accurate
        textRequest.usesLanguageCorrection = false
        textRequest.minimumTextHeight = 0.01

        // Back-camera buffers arrive landscape; the UI is portrait.
        let handler = VNImageRequestHandler(
            cvPixelBuffer: pixelBuffer,
            orientation: .right,
            options: [:]
        )
        do {
            try handler.perform([barcodeRequest, textRequest])
        } catch {
            return
        }

        let barcodePayloads = (barcodeRequest.results ?? [])
            .compactMap { $0.payloadStringValue }
        for payload in barcodePayloads {
            if let vin = VinValidator.extractVin(from: payload),
               VinValidator.hasValidCheckDigit(vin) {
                // Check-digit-valid barcode read: capture instantly,
                // no confirmation friction.
                capture(vin)
                return
            }
        }

        let lines = (textRequest.results ?? [])
            .compactMap { $0.topCandidates(1).first?.string }
        let seenText = lines.joined(separator: "\n")

        if let vin = VinValidator.extractVin(from: seenText) {
            if VinValidator.hasValidCheckDigit(vin) {
                // Clean OCR read, check digit valid: confident capture —
                // VinScanView auto-saves it with zero taps.
                capture(vin)
            } else {
                // Exact-looking OCR read whose check digit fails: never
                // auto-accept; offer it for explicit confirmation.
                applyScanResult(
                    candidate: VinValidator.Candidate(vin: vin, checkDigitOk: false),
                    sawText: true,
                    seenText: seenText
                )
            }
            return
        }

        // A barcode that read as a VIN shape but failed the check
        // digit, or the best fuzzy OCR read, goes to the user for
        // confirmation instead of being silently discarded.
        var candidate: VinValidator.Candidate? = nil
        for payload in barcodePayloads {
            if let found = VinValidator.bestCandidate(from: payload) {
                candidate = found
                break
            }
        }
        if candidate == nil {
            candidate = VinValidator.bestCandidate(from: seenText)
        }
        applyScanResult(
            candidate: candidate,
            sawText: !lines.isEmpty || !barcodePayloads.isEmpty,
            seenText: seenText
        )
    }
}

// MARK: - Preview

private final class VinPreviewView: UIView {
    override class var layerClass: AnyClass { AVCaptureVideoPreviewLayer.self }
    var previewLayer: AVCaptureVideoPreviewLayer {
        // layerClass above guarantees the type; fall back to a
        // detached layer (blank preview, manual entry still works)
        // rather than ever crashing on a cast.
        layer as? AVCaptureVideoPreviewLayer ?? AVCaptureVideoPreviewLayer()
    }
}

private struct VinCameraPreview: UIViewRepresentable {
    let controller: VinCameraController

    func makeUIView(context: Context) -> VinPreviewView {
        let view = VinPreviewView()
        view.previewLayer.session = controller.session
        view.previewLayer.videoGravity = .resizeAspectFill
        view.previewLayer.connection?.videoOrientation = .portrait
        controller.previewLayer = view.previewLayer
        return view
    }

    func updateUIView(_ uiView: VinPreviewView, context: Context) {
        if uiView.previewLayer.session !== controller.session {
            uiView.previewLayer.session = controller.session
        }
        controller.previewLayer = uiView.previewLayer
    }
}

// MARK: - Scanner view

struct VinCameraView: View {
    @ObservedObject var controller: VinCameraController
    @Environment(\.accessibilityReduceMotion) private var reduceMotion
    @State private var focusPoint: CGPoint? = nil
    @State private var baseZoom: CGFloat = 1

    var body: some View {
        Group {
            switch controller.accessState {
            case .authorized:
                scanner
            case .denied:
                deniedCard
            case .unavailable(let message):
                messageCard(message)
            case .notDetermined:
                messageCard("Camera access is needed to scan the VIN barcode. You can also type the VIN in below.")
            }
        }
        .animation(reduceMotion ? nil : .spring(response: 0.35, dampingFraction: 0.85),
                   value: controller.foundVin)
        .animation(reduceMotion ? nil : .spring(response: 0.35, dampingFraction: 0.85),
                   value: controller.candidate)
    }

    private var scanner: some View {
        ZStack {
            VinCameraPreview(controller: controller)

            // Dec 14 overhaul: green corner-bracket lock frame +
            // laser line (Liv's VIN mockup), dimmed outside.
            Color.black.opacity(0.35).ignoresSafeArea()
            VinLockFrame(locked: controller.foundVin != nil)
                .frame(maxWidth: .infinity).frame(height: 130)
                .padding(.horizontal, 18)

            if controller.foundVin != nil {
                Image(systemName: "checkmark.circle.fill")
                    .font(.system(size: 54, weight: .bold))
                    .foregroundColor(AppTheme.statusGood)
                    .shadow(color: .black.opacity(0.45), radius: 6, y: 2)
            }

            if let focusPoint {
                Circle()
                    .stroke(Color.white, lineWidth: 1.5)
                    .frame(width: 64, height: 64)
                    .position(focusPoint)
            }

            VStack {
                HStack {
                    Spacer()
                    if controller.hasTorch {
                        Button {
                            controller.toggleTorch()
                        } label: {
                            HStack(spacing: 5) {
                                Image(systemName: controller.torchOn ? "flashlight.on.fill" : "flashlight.off.fill")
                                    .font(.system(size: 14, weight: .semibold))
                                Text("Flash")
                                    .font(.system(size: 13, weight: .semibold))
                            }
                            .foregroundColor(.white)
                            .padding(.horizontal, 12)
                            .padding(.vertical, 8)
                            .background(Color.black.opacity(0.55))
                            .clipShape(Capsule())
                        }
                        .buttonStyle(.plain)
                        .accessibilityLabel(controller.torchOn ? "Turn flashlight off" : "Turn flashlight on")
                    }
                }
                Spacer()
                statusBar
            }
            .padding(12)
        }
        .frame(height: 430)
        .clipShape(RoundedRectangle(cornerRadius: 16))
        .contentShape(Rectangle())
        .gesture(
            SpatialTapGesture()
                .onEnded { value in
                    focusPoint = value.location
                    controller.focus(atLayerPoint: value.location)
                    DispatchQueue.main.asyncAfter(deadline: .now() + 0.8) {
                        focusPoint = nil
                    }
                }
                .simultaneously(with:
                    MagnificationGesture()
                        .onChanged { value in
                            controller.setZoom(baseZoom * value)
                        }
                        .onEnded { _ in
                            baseZoom = controller.currentZoom
                        }
                )
        )
    }

    private var statusBar: some View {
        VStack(alignment: .leading, spacing: 3) {
            if let foundVin = controller.foundVin {
                Text("VIN Locked · 17/17 chars")
                    .font(.system(size: 13, weight: .bold))
                    .foregroundColor(AppTheme.statusGood)
                Text(foundVin)
                    .font(.system(size: 15, weight: .semibold, design: .monospaced))
                    .foregroundColor(.white)
            } else if controller.candidate != nil {
                Text("Possible VIN below — check it against the plate")
                    .font(.system(size: 13, weight: .semibold))
                    .foregroundColor(.white)
            } else {
                Text(controller.liveHint)
                    .font(.system(size: 13, weight: .semibold))
                    .foregroundColor(.white)
                // 17-char progress: fills as readable VIN chars appear.
                HStack(spacing: 3) {
                    ForEach(0..<17, id: \.self) { i in
                        Capsule().fill(i < min(17, controller.lastSeenText.filter { $0.isLetter || $0.isNumber }.count)
                                       ? AppTheme.statusGood : Color.white.opacity(0.25))
                            .frame(width: 10, height: 4)
                    }
                }
                Text(controller.lastSeenText.isEmpty
                     ? "Searching for VIN — line it up in the green frame"
                     : "Camera sees: \(controller.lastSeenText)")
                    .font(.system(size: 11, design: .monospaced))
                    .foregroundColor(.white.opacity(0.75))
                    .lineLimit(2)
            }
        }
        .frame(maxWidth: .infinity, alignment: .leading)
        .padding(.horizontal, 12)
        .padding(.vertical, 9)
        .background(Color.black.opacity(0.65))
        .clipShape(RoundedRectangle(cornerRadius: 10))
    }

    private var deniedCard: some View {
        VStack(alignment: .leading, spacing: 10) {
            Text("Camera access is off")
                .font(.system(size: 15, weight: .semibold))
                .foregroundColor(AppTheme.textPrimary)
            Text("Cosmic needs the camera to scan the VIN barcode. Turn it on in Settings, or type the VIN in below.")
                .font(.system(size: 13))
                .foregroundColor(AppTheme.textSecondary)
            CosmicButton(title: "Open Settings", icon: "gearshape.fill", style: .secondary) {
                if let url = URL(string: UIApplication.openSettingsURLString) {
                    UIApplication.shared.open(url)
                }
            }
            .frame(maxWidth: .infinity)
        }
        .padding()
        .frame(maxWidth: .infinity, alignment: .leading)
        .cosmicCard()
    }

    private func messageCard(_ message: String) -> some View {
        Text(message)
            .font(.system(size: 13))
            .foregroundColor(AppTheme.textSecondary)
            .padding()
            .frame(maxWidth: .infinity, alignment: .leading)
            .cosmicCard()
    }
}


/// Corner brackets + laser line for the VIN lock frame.
private struct VinLockFrame: View {
    var locked: Bool
    @State private var laserUp = false
    var body: some View {
        GeometryReader { geo in
            let w = geo.size.width, h = geo.size.height, len: CGFloat = 34
            let color = locked ? AppTheme.statusGood : Color(hex: "2EE66B")
            ZStack {
                ForEach(0..<4, id: \.self) { corner in
                    Path { p in
                        let x: CGFloat = corner % 2 == 0 ? 0 : w
                        let y: CGFloat = corner < 2 ? 0 : h
                        let dx: CGFloat = corner % 2 == 0 ? len : -len
                        let dy: CGFloat = corner < 2 ? len : -len
                        p.move(to: CGPoint(x: x + dx, y: y))
                        p.addLine(to: CGPoint(x: x, y: y))
                        p.addLine(to: CGPoint(x: x, y: y + dy))
                    }
                    .stroke(color, style: StrokeStyle(lineWidth: 4, lineCap: .round))
                }
                if !locked {
                    Capsule().fill(color.opacity(0.85)).frame(width: w * 0.92, height: 2)
                        .shadow(color: color, radius: 6)
                        .offset(y: laserUp ? -h * 0.38 : h * 0.38)
                        .animation(.easeInOut(duration: 1.4).repeatForever(autoreverses: true), value: laserUp)
                        .onAppear { laserUp = true }
                }
            }
        }
        .accessibilityHidden(true)
    }
}
