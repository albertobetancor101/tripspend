import SwiftUI

/// Hoja modal con el formulario de nuevo gasto o de edición (CU1).
struct ExpenseFormView: View {

    @State private var viewModel: ExpenseFormViewModel
    /// Se llama tras guardar con el mensaje para la pantalla anterior.
    let onSaved: (String) -> Void

    @Environment(\.dismiss) private var dismiss
    /// El borrador sobrevive al paso a segundo plano (y al cierre de la app por el sistema).
    @SceneStorage("newExpenseDraft") private var savedDraft = ""
    @State private var showingCurrencyPicker = false
    @State private var restored = false
    @FocusState private var focusedField: Field?

    private enum Field: Hashable { case amount, concept, place }

    init(viewModel: ExpenseFormViewModel, onSaved: @escaping (String) -> Void) {
        _viewModel = State(initialValue: viewModel)
        self.onSaved = onSaved
    }

    var body: some View {
        NavigationStack {
            Group {
                if viewModel.notFound {
                    ContentUnavailableView("This expense no longer exists.", systemImage: "questionmark.folder")
                } else {
                    form
                }
            }
            .navigationTitle(viewModel.isEditing ? Text("Edit expense") : Text("New expense"))
            .navigationBarTitleDisplayMode(.inline)
            .toolbar {
                ToolbarItem(placement: .cancellationAction) {
                    Button("Cancel") {
                        if !viewModel.isEditing { savedDraft = "" }
                        dismiss()
                    }
                }
                ToolbarItem(placement: .confirmationAction) {
                    if viewModel.isSaving {
                        ProgressView()
                    } else {
                        Button("Save") { save(asPending: false) }
                            .disabled(viewModel.notFound)
                    }
                }
            }
            .sheet(isPresented: $showingCurrencyPicker) {
                CurrencyPicker(currencies: viewModel.currencies, selected: viewModel.draft.currency) {
                    viewModel.draft.currency = $0
                }
            }
            // Si la API falla al guardar: Reintentar o guardar como pendiente.
            .alert(
                Text("Could not get the rate"),
                isPresented: Binding(
                    get: { viewModel.saveConversionError != nil },
                    set: { if !$0 { viewModel.saveConversionError = nil } }
                ),
                presenting: viewModel.saveConversionError
            ) { _ in
                Button("Retry") { save(asPending: false) }
                Button("Save as pending") { save(asPending: true) }
                Button("Cancel", role: .cancel) {}
            } message: { error in
                Text("\(error.message)\n\nYou can retry or save the expense as pending: it will be converted automatically when the connection returns.")
            }
        }
        .interactiveDismissDisabled(viewModel.isSaving)
        .onAppear(perform: restoreDraftIfNeeded)
        .onChange(of: viewModel.draft) { _, newValue in
            if !viewModel.isEditing && restored { savedDraft = newValue.encoded() }
        }
        .task { await viewModel.refreshCurrencies() }
        .task(id: viewModel.rateRequestKey) { await viewModel.loadRate() }
    }

    // MARK: - Formulario

    private var form: some View {
        Form {
            Section {
                TextField("Amount", text: $viewModel.draft.amountText)
                    .keyboardType(.decimalPad)
                    .font(.title2.monospacedDigit())
                    .focused($focusedField, equals: .amount)
                    .accessibilityLabel(Text("Amount"))
                if let error = viewModel.amountError {
                    FieldError(text: error.message)
                }

                Button {
                    showingCurrencyPicker = true
                } label: {
                    LabeledContent {
                        Text(verbatim: viewModel.draft.currency)
                            .font(.body.monospaced().weight(.semibold))
                    } label: {
                        Text("Currency")
                    }
                }
                .tint(.primary)

                TextField("Concept", text: $viewModel.draft.concept)
                    .focused($focusedField, equals: .concept)
                    .submitLabel(.next)
                if viewModel.conceptError {
                    FieldError(text: String(localized: "Enter a concept."))
                }

                Picker(selection: $viewModel.draft.category) {
                    ForEach(Category.allCases) { category in
                        Label {
                            Text(verbatim: category.title)
                        } icon: {
                            Image(systemName: category.systemImage)
                        }
                        .tag(category)
                    }
                } label: {
                    Text("Category")
                }

                DatePicker(
                    "Date",
                    selection: Binding(
                        get: { viewModel.draft.date.date() },
                        set: { viewModel.draft.date = LocalDay($0) }
                    ),
                    in: ...Date(),
                    displayedComponents: .date
                )
            }

            conversionSection
            locationSection
        }
    }

    // MARK: - Conversión previa

    private var conversionSection: some View {
        Section {
            switch viewModel.rateState {
            case .idle:
                EmptyView()
            case .loading:
                HStack {
                    ProgressView()
                    Text("Getting the rate…")
                        .foregroundStyle(.secondary)
                }
            case .ready(let rate, _):
                if rate.base == rate.quote {
                    Text("Same currency as the base: no conversion needed.")
                        .foregroundStyle(.secondary)
                } else {
                    if let converted = viewModel.convertedPreview {
                        Text(verbatim: "≈ " + Formatters.money(converted, currency: rate.quote))
                            .font(.title3.bold().monospacedDigit())
                    } else {
                        Text("Enter an amount to see the conversion.")
                            .foregroundStyle(.secondary)
                    }
                    // La regla del CU1: la tasa de la fecha del gasto se muestra junto al resultado.
                    Text("1 \(rate.base) = \(Formatters.rate(rate.rate)) \(rate.quote) (rate of \(Formatters.day(rate.date)))")
                        .font(.footnote)
                        .foregroundStyle(.secondary)
                }
            case .failed(let error):
                Label {
                    VStack(alignment: .leading, spacing: 4) {
                        Text(verbatim: error.message)
                        Text("You can save it as pending anyway; it will be converted when the connection returns.")
                            .font(.footnote)
                            .foregroundStyle(.secondary)
                    }
                } icon: {
                    Image(systemName: "exclamationmark.triangle.fill")
                        .foregroundStyle(.orange)
                }
                Button("Retry") { viewModel.retryRate() }
            }
        } header: {
            Text("Conversion to \(viewModel.baseCurrency)")
        }
    }

    // MARK: - Ubicación

    private var locationSection: some View {
        Section {
            if let latitude = viewModel.draft.latitude, let longitude = viewModel.draft.longitude {
                Label {
                    Text("Map position: \(Formatters.coordinate(latitude)), \(Formatters.coordinate(longitude))")
                } icon: {
                    Image(systemName: "mappin.circle.fill")
                        .foregroundStyle(.tint)
                }
                .font(.footnote)
                Button("Remove location", role: .destructive) { viewModel.removeLocation() }
            } else {
                Button {
                    Task { await viewModel.useCurrentLocation() }
                } label: {
                    if viewModel.locationStatus == .locating {
                        HStack {
                            ProgressView()
                            Text("Getting your location…")
                        }
                    } else {
                        Label("Use my current location", systemImage: "location.fill")
                    }
                }
                .disabled(viewModel.locationStatus == .locating)
            }

            switch viewModel.locationStatus {
            case .denied:
                FieldError(text: String(localized: "Location permission denied. You can type the place by hand."))
            case .unavailable:
                FieldError(text: String(localized: "Your location is not available (GPS off or no signal). You can type the place by hand."))
            default:
                EmptyView()
            }

            TextField("Place (optional)", text: $viewModel.draft.placeName, prompt: Text("e.g. Hotel Chelsea, New York"))
                .focused($focusedField, equals: .place)
                .textInputAutocapitalization(.words)
                .onChange(of: viewModel.draft.placeName) { _, _ in viewModel.placeChanged() }
        } header: {
            Text("Location")
        } footer: {
            Text("When saving, the place will be located on the map.")
        }
    }

    // MARK: - Acciones

    private func save(asPending: Bool) {
        focusedField = nil
        Task {
            guard let outcome = await viewModel.save(asPending: asPending) else { return }
            if !viewModel.isEditing { savedDraft = "" }
            onSaved(outcome.message)
            dismiss()
        }
    }

    private func restoreDraftIfNeeded() {
        guard !restored else { return }
        if !viewModel.isEditing, let draft = FormDraft.decode(savedDraft) {
            viewModel.draft = draft
        }
        restored = true
    }
}

/// Mensaje de error bajo un campo (icono + texto, no solo color).
private struct FieldError: View {
    let text: String

    var body: some View {
        Label {
            Text(verbatim: text)
        } icon: {
            Image(systemName: "exclamationmark.circle.fill")
        }
        .font(.footnote)
        .foregroundStyle(.red)
    }
}
