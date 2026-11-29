package com.nestscout.a2ui.android.core.catalog.components.common

import androidx.a2ui.compose.runtime.A2uiComponentScope

object NestScoutActionNames {
    const val REQUEST_VISIT = "request_visit"
    const val COMPARE_PROPERTIES = "compare_properties"
    const val REFINE_FILTERS = "refine_filters"
    const val SUBMIT_VISIT = "submit_visit"
}

fun A2uiComponentScope.dispatchNestScoutAction(
    actionName: String,
    context: Map<String, Any?> = emptyMap(),
) {
    dispatchAction(
        mapOf(
            "event" to mapOf(
                "name" to actionName,
                "context" to context,
            ),
        ),
    )
}
