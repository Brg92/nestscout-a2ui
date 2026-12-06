# Aggiungi il tuo componente A2UI (Guida minima in 5 passi)

Questa guida usa `NeighborhoodChipV2` (`urn:nestscout:v2:NeighborhoodChip`) come esempio minimale completo.

## 1. Definisci le props nel contratto (`:shared:a2ui-contract`)
- Aggiungi l'ID in `A2uiCatalogIds.kt` (`A2uiCatalogIds.V2.NEIGHBORHOOD_CHIP` e `allComponents`).
- Aggiungi la data class `@Serializable` in `NestScoutComponents.kt`:
  ```kotlin
  @Serializable
  data class NeighborhoodChipV2Props(
      val name: String,
      val selectedBinding: DataBindingPath,
  )
  ```
- Aggiorna `ContractJsonSchemaGenerator.kt` (`v2Schemas()`) e `ContractSchemaValidator.kt` (`validateComponent(...)`).

## 2. Scrivi l'`A2uiComponent` (`:android:core:a2ui-catalog`)
Vedi `NeighborhoodChipComponents.kt`:
- Dichiara le `A2uiProperty` (`A2uiProperty.string`, `A2uiProperty.dynamicBoolean`, ecc.).
- Implementa `isReady(properties)` per lo stato skeleton.
- Implementa `Content(properties, modifier)` usando `properties.bind(...)` e `properties.bindUpdater(...)`.
- Aggiungi `TrackCatalogRecomposition(...)` e una `@Preview` per Android Studio.

## 3. Registralo nel catalogo (`NestScoutCatalogRegistry.kt`)
Aggiungi il componente a `DEFAULT_V2_COMPONENTS` (o `DEFAULT_V1_COMPONENTS`).

## 4. Verifica la validazione client (`:android:core:security`)
`PayloadSanitizer` valida automaticamente:
- Che il tipo di componente sia consentito dalle `ClientCapabilities` negoziate.
- Lo schema tramite `ContractSchemaValidator.validateComponent`.
- Tutti i binding path ricorsivamente (`inspectNestedBindingPaths`).

## 5. Aggiungi una fixture JSONL di test (`:android:core:network`)
Aggiungi un nodo `{"id":"chip-isola","component":{"urn:nestscout:v2:NeighborhoodChip":{"name":"Isola","selectedBinding":{"path":"/chips/isola"}}}}` in una fixture sotto `android/core/network/src/main/assets/replay/` e verifica che i test delle fixture passino.
