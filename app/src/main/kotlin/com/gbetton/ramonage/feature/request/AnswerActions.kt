package com.gbetton.ramonage.feature.request

/** How a request is answered: the slot chosen is accepted, or the request refused once confirmed. */
internal class AnswerActions(val onAccept: () -> Unit, val onRefuse: () -> Unit)
