import SwiftUI
import PhotosUI
import UIKit

// My keys: a photo of each key, which car it's for, and the cut code —
// only if you type it. We never make up a cut code. Saved on this phone only.

struct KeyVaultView: View {
    @Environment(\.dismiss) private var dismiss
    @ObservedObject private var store = KeyVaultStore.shared

    @State private var showAdd = false
    @State private var selectedEntry: KeyVaultEntry?

    var body: some View {
            ZStack {
                AppTheme.backgroundDark.ignoresSafeArea()
                if store.entries.isEmpty {
                    VStack(spacing: 12) {
                        CarKeyFobIcon(color: AppTheme.textDim)
                            .frame(width: 48, height: 48)
                        Text("No keys saved yet")
                            .font(.system(size: 18, weight: .semibold))
                            .foregroundColor(AppTheme.textPrimary)
                        Text("Save a photo of each key and which car it's for, so a locksmith has what they need. Saved keys, cut codes and photos are encrypted on this phone only.")
                            .font(.system(size: 14))
                            .foregroundColor(AppTheme.textSecondary)
                            .multilineTextAlignment(.center)
                            .padding(.horizontal, 32)
                        CosmicButton(title: "Add a key", icon: "plus", style: .primary) { showAdd = true }
                    }
                } else {
                    ScrollView {
                        LazyVStack(spacing: 10) {
                            if let error = store.lastError {
                                Text(error)
                                    .font(.system(size: 13))
                                    .foregroundColor(AppTheme.statusWarning)
                                    .frame(maxWidth: .infinity, alignment: .leading)
                            }
                            Text("Encrypted on this phone only — photos and cut codes never leave it.")
                                .font(.system(size: 12))
                                .foregroundColor(AppTheme.textDim)
                                .frame(maxWidth: .infinity, alignment: .leading)
                            ForEach(store.entries) { entry in
                                Button { selectedEntry = entry } label: {
                                    keyRow(entry)
                                }
                                .buttonStyle(.plain)
                            }
                        }
                        .padding()
                    }
                }
            }
            .navigationTitle("My keys")
            .navigationBarTitleDisplayMode(.inline)
            .toolbar {
                ToolbarItem(placement: .navigationBarLeading) {
                    Button("Close") { dismiss() }.foregroundColor(AppTheme.neonBlue)
                }
                ToolbarItem(placement: .navigationBarTrailing) {
                    Button { showAdd = true } label: { Image(systemName: "plus") }
                        .foregroundColor(AppTheme.neonBlue)
                }
            }
            .sheet(isPresented: $showAdd) { NavigationStack { AddKeyView() } }
            .sheet(item: $selectedEntry) { entry in NavigationStack { KeyDetailView(entry: entry) } }
    }

    private func keyRow(_ entry: KeyVaultEntry) -> some View {
        HStack(spacing: 12) {
            if let image = store.photoImage(for: entry) {
                Image(uiImage: image)
                    .resizable()
                    .scaledToFill()
                    .frame(width: 56, height: 56)
                    .clipShape(RoundedRectangle(cornerRadius: 10))
            } else {
                ZStack {
                    RoundedRectangle(cornerRadius: 10).fill(AppTheme.surfaceVariant).frame(width: 56, height: 56)
                    Image(systemName: "key.fill").foregroundColor(AppTheme.neonBlue)
                }
            }
            VStack(alignment: .leading, spacing: 3) {
                Text(entry.label)
                    .font(.system(size: 16, weight: .semibold))
                    .foregroundColor(AppTheme.textPrimary)
                Text(entry.vin.isEmpty ? "No car linked yet" : entry.vin)
                    .font(.system(size: 12, design: .monospaced))
                    .foregroundColor(AppTheme.textDim)
                Text(entry.hasCutCode ? "Cut code saved" : "No cut code — that's fine")
                    .font(.system(size: 12))
                    .foregroundColor(entry.hasCutCode ? AppTheme.statusGood : AppTheme.textDim)
            }
            Spacer()
            Image(systemName: "chevron.right").foregroundColor(AppTheme.textDim).font(.system(size: 12))
        }
        .padding()
        .cosmicCard()
    }
}

struct AddKeyView: View {
    @Environment(\.dismiss) private var dismiss
    @ObservedObject private var store = KeyVaultStore.shared

    @State private var label = ""
    @State private var vin = ""
    @State private var cutCode = ""
    @State private var photoData: Data?
    @State private var photoImage: UIImage?
    @State private var pickerItem: PhotosPickerItem?
    @State private var showCamera = false

    var body: some View {
            ZStack {
                AppTheme.backgroundDark.ignoresSafeArea()
                ScrollView {
                    VStack(alignment: .leading, spacing: 16) {
                        if let photoImage {
                            Image(uiImage: photoImage)
                                .resizable()
                                .scaledToFit()
                                .frame(maxHeight: 220)
                                .clipShape(RoundedRectangle(cornerRadius: 12))
                                .frame(maxWidth: .infinity)
                        }
                        HStack(spacing: 10) {
                            PhotosPicker(selection: $pickerItem, matching: .images) {
                                Label("Choose photo", systemImage: "photo")
                                    .font(.system(size: 14, weight: .semibold))
                                    .foregroundColor(AppTheme.neonBlue)
                                    .frame(maxWidth: .infinity)
                                    .padding(.vertical, 12)
                                    .background(AppTheme.neonBlue.opacity(0.1))
                                    .clipShape(RoundedRectangle(cornerRadius: 10))
                            }
                            Button {
                                showCamera = true
                            } label: {
                                Label("Camera", systemImage: "camera")
                                    .font(.system(size: 14, weight: .semibold))
                                    .foregroundColor(AppTheme.neonBlue)
                                    .frame(maxWidth: .infinity)
                                    .padding(.vertical, 12)
                                    .background(AppTheme.neonBlue.opacity(0.1))
                                    .clipShape(RoundedRectangle(cornerRadius: 10))
                            }
                        }

                        TextField("Key name — e.g. Honda Civic spare", text: $label)
                            .textFieldStyle(CosmicTextFieldStyle())
                        TextField("Car VIN (optional)", text: $vin)
                            .textInputAutocapitalization(.characters)
                            .autocorrectionDisabled()
                            .textFieldStyle(CosmicTextFieldStyle())
                        TextField("Cut code (only if you know it)", text: $cutCode)
                            .textInputAutocapitalization(.characters)
                            .autocorrectionDisabled()
                            .textFieldStyle(CosmicTextFieldStyle())
                        Text("Leave the cut code blank if you don't know it. Cosmic never makes one up.")
                            .font(.system(size: 12))
                            .foregroundColor(AppTheme.textDim)

                        CosmicButton(title: "Save key", icon: "checkmark", style: .primary) {
                            store.add(label: label, vin: vin, cutCode: cutCode, photoData: photoData)
                            dismiss()
                        }
                        .frame(maxWidth: .infinity)
                        .disabled(label.trimmingCharacters(in: .whitespaces).isEmpty && photoData == nil)
                    }
                    .padding()
                }
            }
            .navigationTitle("Add a key")
            .navigationBarTitleDisplayMode(.inline)
            .toolbar {
                ToolbarItem(placement: .navigationBarTrailing) {
                    Button("Cancel") { dismiss() }.foregroundColor(AppTheme.neonBlue)
                }
            }
            .onChange(of: pickerItem) { item in
                guard let item else { return }
                Task {
                    if let data = try? await item.loadTransferable(type: Data.self) {
                        photoData = data
                        photoImage = UIImage(data: data)
                    }
                }
            }
            .sheet(isPresented: $showCamera) {
                CameraPicker(imageData: $photoData, image: $photoImage)
            }
    }
}

struct KeyDetailView: View {
    let entry: KeyVaultEntry
    @Environment(\.dismiss) private var dismiss
    @ObservedObject private var store = KeyVaultStore.shared

    var body: some View {
            ZStack {
                AppTheme.backgroundDark.ignoresSafeArea()
                ScrollView {
                    VStack(alignment: .leading, spacing: 16) {
                        if let image = store.photoImage(for: entry) {
                            Image(uiImage: image)
                                .resizable()
                                .scaledToFit()
                                .frame(maxHeight: 300)
                                .clipShape(RoundedRectangle(cornerRadius: 12))
                                .frame(maxWidth: .infinity)
                        }
                        Text(entry.label)
                            .font(.system(size: 22, weight: .bold))
                            .foregroundColor(AppTheme.textPrimary)
                        Text(entry.vin.isEmpty ? "No car linked yet" : "Car VIN: \(entry.vin)")
                            .font(.system(size: 14, design: .monospaced))
                            .foregroundColor(AppTheme.textSecondary)
                        Text(entry.hasCutCode ? "Cut code: \(entry.cutCode)" : "Cut code: not saved")
                            .font(.system(size: 15, design: .monospaced))
                            .foregroundColor(AppTheme.textSecondary)

                        VStack(alignment: .leading, spacing: 8) {
                            Text("What a locksmith needs")
                                .font(.system(size: 13, weight: .semibold))
                                .foregroundColor(AppTheme.textDim)
                                .textCase(.uppercase)
                            Text("1. A photo of the key\n2. The car and its VIN\n3. The cut code — only if you have it")
                                .font(.system(size: 14))
                                .foregroundColor(AppTheme.textSecondary)
                        }
                        .padding()
                        .cosmicCard()
                        .frame(maxWidth: .infinity, alignment: .leading)

                        Button(role: .destructive) {
                            store.remove(entry)
                            dismiss()
                        } label: {
                            Text("Delete this key")
                                .font(.system(size: 14, weight: .semibold))
                                .foregroundColor(AppTheme.statusCritical)
                                .frame(maxWidth: .infinity)
                                .padding(.vertical, 12)
                        }
                    }
                    .padding()
                }
            }
            .navigationTitle("Key")
            .navigationBarTitleDisplayMode(.inline)
            .toolbar {
                ToolbarItem(placement: .navigationBarTrailing) {
                    Button("Close") { dismiss() }.foregroundColor(AppTheme.neonBlue)
                }
            }
    }
}

// MARK: - Shared text-field look

struct CosmicTextFieldStyle: TextFieldStyle {
    func _body(configuration: TextField<Self._Label>) -> some View {
        configuration
            .font(.system(size: 15))
            .foregroundColor(AppTheme.textPrimary)
            .padding()
            .background(AppTheme.surfaceVariant)
            .clipShape(RoundedRectangle(cornerRadius: 10))
    }
}

// MARK: - Camera picker (UIImagePickerController)

struct CameraPicker: UIViewControllerRepresentable {
    @Binding var imageData: Data?
    @Binding var image: UIImage?
    @Environment(\.dismiss) private var dismiss

    func makeUIViewController(context: Context) -> UIImagePickerController {
        let picker = UIImagePickerController()
        picker.sourceType = .camera
        picker.delegate = context.coordinator
        return picker
    }

    func updateUIViewController(_ uiViewController: UIImagePickerController, context: Context) {}

    func makeCoordinator() -> Coordinator { Coordinator(self) }

    final class Coordinator: NSObject, UIImagePickerControllerDelegate, UINavigationControllerDelegate {
        let parent: CameraPicker

        init(_ parent: CameraPicker) { self.parent = parent }

        func imagePickerController(_ picker: UIImagePickerController, didFinishPickingMediaWithInfo info: [UIImagePickerController.InfoKey: Any]) {
            if let picked = info[.originalImage] as? UIImage {
                parent.image = picked
                parent.imageData = picked.jpegData(compressionQuality: 0.8)
            }
            parent.dismiss()
        }

        func imagePickerControllerDidCancel(_ picker: UIImagePickerController) {
            parent.dismiss()
        }
    }
}
