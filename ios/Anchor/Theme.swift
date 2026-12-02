import SwiftUI

struct AnchorPalette {
    let paper: Color
    let ink: Color
    let surface: Color
    let muted: Color
    let pine: Color
    let onPine: Color
    let tint: Color
    let line: Color

    static func forScheme(_ scheme: ColorScheme) -> AnchorPalette {
        if scheme == .dark {
            return AnchorPalette(
                paper: Color(red: 0x12 / 255, green: 0x13 / 255, blue: 0x11 / 255),
                ink: Color(red: 0xF3 / 255, green: 0xED / 255, blue: 0xE3 / 255),
                surface: Color(red: 0x1C / 255, green: 0x1B / 255, blue: 0x18 / 255),
                muted: Color(red: 0xB7 / 255, green: 0xAF / 255, blue: 0xA3 / 255),
                pine: Color(red: 0x8F / 255, green: 0xBF / 255, blue: 0xB2 / 255),
                onPine: Color(red: 0x10 / 255, green: 0x28 / 255, blue: 0x24 / 255),
                tint: Color(red: 0x24 / 255, green: 0x30 / 255, blue: 0x2C / 255),
                line: Color(red: 0x34 / 255, green: 0x32 / 255, blue: 0x2C / 255)
            )
        }
        return AnchorPalette(
            paper: Color(red: 0xF3 / 255, green: 0xEF / 255, blue: 0xE6 / 255),
            ink: Color(red: 0x1C / 255, green: 0x19 / 255, blue: 0x15 / 255),
            surface: Color(red: 0xFF / 255, green: 0xFC / 255, blue: 0xF8 / 255),
            muted: Color(red: 0x5E / 255, green: 0x58 / 255, blue: 0x4F / 255),
            pine: Color(red: 0x1E / 255, green: 0x4A / 255, blue: 0x42 / 255),
            onPine: Color(red: 0xF6 / 255, green: 0xF3 / 255, blue: 0xEC / 255),
            tint: Color(red: 0xE6 / 255, green: 0xF1 / 255, blue: 0xED / 255),
            line: Color(red: 0xE3 / 255, green: 0xDB / 255, blue: 0xD0 / 255)
        )
    }
}

private struct PaletteKey: EnvironmentKey {
    static let defaultValue = AnchorPalette.forScheme(.light)
}

extension EnvironmentValues {
    var anchorPalette: AnchorPalette {
        get { self[PaletteKey.self] }
        set { self[PaletteKey.self] = newValue }
    }
}

struct PaperScreen<Content: View>: View {
    @Environment(\.anchorPalette) private var palette
    @ViewBuilder var content: () -> Content

    var body: some View {
        ZStack {
            palette.paper.ignoresSafeArea()
            content()
                .foregroundStyle(palette.ink)
        }
    }
}

struct PrimaryButton: View {
    let title: String
    var enabled: Bool = true
    let action: () -> Void
    @Environment(\.anchorPalette) private var palette

    var body: some View {
        Button(action: action) {
            Text(title)
                .font(.body.weight(.medium))
                .foregroundStyle(palette.onPine)
                .frame(maxWidth: .infinity)
                .frame(minHeight: 52)
                .background(palette.pine.opacity(enabled ? 1 : 0.4))
                .clipShape(RoundedRectangle(cornerRadius: 16, style: .continuous))
        }
        .buttonStyle(.plain)
        .disabled(!enabled)
    }
}

struct SecondaryButton: View {
    let title: String
    let action: () -> Void
    @Environment(\.anchorPalette) private var palette

    var body: some View {
        Button(action: action) {
            Text(title)
                .font(.body.weight(.medium))
                .foregroundStyle(palette.pine)
                .frame(maxWidth: .infinity)
                .frame(minHeight: 52)
                .background(
                    RoundedRectangle(cornerRadius: 16, style: .continuous)
                        .stroke(palette.pine, lineWidth: 1.5)
                )
        }
        .buttonStyle(.plain)
    }
}

struct EqualChoices: View {
    let leading: String
    let trailing: String
    let leadingAction: () -> Void
    let trailingAction: () -> Void

    var body: some View {
        HStack(spacing: 12) {
            SecondaryButton(title: leading, action: leadingAction)
            PrimaryButton(title: trailing, action: trailingAction)
        }
    }
}

struct QuietButton: View {
    let title: String
    let action: () -> Void
    @Environment(\.anchorPalette) private var palette

    var body: some View {
        Button(action: action) {
            Text(title)
                .font(.body.weight(.medium))
                .foregroundStyle(palette.pine)
                .frame(minHeight: 44)
        }
        .buttonStyle(.plain)
    }
}

struct Card<Content: View>: View {
    @Environment(\.anchorPalette) private var palette
    @ViewBuilder var content: () -> Content

    var body: some View {
        VStack(alignment: .leading, spacing: 8) {
            content()
        }
        .padding(18)
        .frame(maxWidth: .infinity, alignment: .leading)
        .background(palette.surface)
        .clipShape(RoundedRectangle(cornerRadius: 20, style: .continuous))
    }
}

struct MutedText: View {
    let text: String
    @Environment(\.anchorPalette) private var palette

    var body: some View {
        Text(text)
            .font(.body)
            .foregroundStyle(palette.muted)
            .fixedSize(horizontal: false, vertical: true)
    }
}

struct AnchorField: View {
    let title: String
    let text: Binding<String>
    var prompt: String = ""
    @Environment(\.anchorPalette) private var palette

    var body: some View {
        VStack(alignment: .leading, spacing: 6) {
            Text(title)
                .font(.subheadline.weight(.medium))
                .foregroundStyle(palette.muted)
            TextField(prompt, text: text)
                .textInputAutocapitalization(.never)
                .autocorrectionDisabled()
                .padding(14)
                .background(palette.paper)
                .clipShape(RoundedRectangle(cornerRadius: 12, style: .continuous))
                .foregroundStyle(palette.ink)
        }
    }
}
