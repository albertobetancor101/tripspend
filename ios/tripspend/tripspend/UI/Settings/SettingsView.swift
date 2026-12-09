import SwiftUI

/// Pestaña Ajustes. En iOS el idioma se cambia en los ajustes del sistema
/// (Ajustes › TripSpend › Idioma), como indica la propuesta.
struct SettingsView: View {

    @State private var viewModel: SettingsViewModel
    @State private var showingCurrencyPicker = false
    @State private var confirmingDeleteAll = false
    @Environment(\.openURL) private var openURL

    init(container: AppContainer) {
        _viewModel = State(initialValue: container.makeSettingsViewModel())
    }

    var body: some View {
        NavigationStack {
            Form {
                Section {
                    Button {
                        showingCurrencyPicker = true
                    } label: {
                        LabeledContent {
                            HStack {
                                if viewModel.isWorking { ProgressView() }
                                Text(verbatim: viewModel.baseCurrency)
                                    .font(.body.monospaced().weight(.semibold))
                            }
                        } label: {
                            Text("Base currency")
                        }
                    }
                    .tint(.primary)
                    .disabled(viewModel.isWorking)
                } header: {
                    Text("Base currency")
                } footer: {
                    Text("Totals are shown in this currency. If you change it, each expense is converted again with the rate of its own date.")
                }

                Section {
                    LabeledContent {
                        Text(verbatim: Locale.current.localizedString(forLanguageCode: Locale.current.language.languageCode?.identifier ?? "") ?? "")
                    } label: {
                        Text("Language")
                    }
                    Button("Change in iOS Settings") {
                        if let url = URL(string: UIApplication.openSettingsURLString) { openURL(url) }
                    }
                } header: {
                    Text("Language")
                } footer: {
                    Text("The app follows the system language. You can choose another language for TripSpend only in Settings › TripSpend › Language.")
                }

                Section {
                    Button {
                        viewModel.loadDemo()
                    } label: {
                        VStack(alignment: .leading, spacing: 2) {
                            Text("Load sample trip (New York)")
                            Text("Adds sample expenses in USD and EUR from the seed file.")
                                .font(.footnote)
                                .foregroundStyle(.secondary)
                        }
                    }
                    Button("Delete all expenses", role: .destructive) { confirmingDeleteAll = true }
                } header: {
                    Text("Data")
                }

                Section {
                    Text("Exchange rates: Frankfurter (frankfurter.dev). Map: Apple MapKit.")
                        .font(.footnote)
                        .foregroundStyle(.secondary)
                } header: {
                    Text("About")
                }
            }
            .navigationTitle(Text("Settings"))
            .sheet(isPresented: $showingCurrencyPicker) {
                CurrencyPicker(currencies: viewModel.currencies, selected: viewModel.baseCurrency) { code in
                    Task { await viewModel.changeBaseCurrency(to: code) }
                }
            }
            .confirmationDialog(
                Text("Delete all expenses?"),
                isPresented: $confirmingDeleteAll,
                titleVisibility: .visible
            ) {
                Button("Delete", role: .destructive) { viewModel.deleteAll() }
            } message: {
                Text("This action cannot be undone.")
            }
            .alert(
                Text(viewModel.message ?? ""),
                isPresented: Binding(
                    get: { viewModel.message != nil },
                    set: { if !$0 { viewModel.message = nil } }
                )
            ) {
                Button("OK", role: .cancel) {}
            }
            .task { await viewModel.refreshCurrencies() }
        }
    }
}
