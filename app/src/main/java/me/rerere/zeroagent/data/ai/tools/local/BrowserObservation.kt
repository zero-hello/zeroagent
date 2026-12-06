package me.rerere.zeroagent.data.ai.tools.local

import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull

private const val MARK_ATTRIBUTE = "data-zeroagent-observed"
private val elementIdPattern = Regex("[a-f0-9]{16}-[1-9][0-9]?")

internal fun observedElementSelector(input: JsonElement): String? {
    val args = input as? JsonObject ?: return null
    val elementId = args["element_id"]
    if (elementId != null) {
        val id = (elementId as? JsonPrimitive)?.contentOrNull ?: return null
        return if (elementIdPattern.matches(id)) "[$MARK_ATTRIBUTE=\"$id\"]" else null
    }
    return (args["selector"] as? JsonPrimitive)?.contentOrNull?.takeIf(String::isNotBlank)
}

/** Labels only. Input values, document source and hidden elements stay out of the observation. */
internal const val BROWSER_OBSERVATION_SCRIPT = """
    (function() {
        const selector = 'a[href],button,input,textarea,select,[contenteditable=true],[role=button],[role=checkbox],[role=switch],[role=tab]';
        document.querySelectorAll('[$MARK_ATTRIBUTE]').forEach(node => node.removeAttribute('$MARK_ATTRIBUTE'));
        const nonce = Array.from(crypto.getRandomValues(new Uint8Array(8)), x => x.toString(16).padStart(2, '0')).join('');
        const elements = [];
        for (const node of document.querySelectorAll(selector)) {
            if (elements.length === 60) break;
            if (node.disabled || node.closest('[inert],[aria-hidden=true]')) continue;
            const rect = node.getBoundingClientRect();
            if (!rect.width || !rect.height || rect.bottom < 0 || rect.top > innerHeight || rect.right < 0 || rect.left > innerWidth) continue;
            if (getComputedStyle(node).visibility !== 'visible') continue;
            const index = elements.length + 1;
            const element_id = nonce + '-' + index;
            node.setAttribute('$MARK_ATTRIBUTE', element_id);
            const field = node.matches('input,textarea,select,[contenteditable=true]');
            const checked = node.matches(':checked') || node.getAttribute('aria-checked') === 'true';
            const selected = node.selected === true || node.getAttribute('aria-pressed') === 'true' || node.getAttribute('aria-selected') === 'true';
            elements.push({index, element_id, tag: node.tagName.toLowerCase(),
                text: field ? '' : (node.innerText || '').trim().slice(0, 160),
                placeholder: (node.getAttribute('placeholder') || '').slice(0, 80),
                aria_label: (node.getAttribute('aria-label') || '').slice(0, 140),
                type: node.getAttribute('type') || node.getAttribute('role'),
                isChecked: checked, isSelected: selected,
                boundingBox: {x:rect.left, y:rect.top, width:rect.width, height:rect.height}});
        }
        const summary = Array.from(document.querySelectorAll('h1,h2,h3,p')).filter(node =>
            node.getClientRects().length && !node.closest('form,[contenteditable],[aria-hidden=true]'))
            .slice(0, 28).map(node => node.innerText).join('\n').slice(0, 2800);
        const viewport = {scroll_x: Math.round(scrollX), scroll_y: Math.round(scrollY), width: innerWidth, height: innerHeight};
        return JSON.stringify({url: location.origin + location.pathname, title: document.title.slice(0,180), summary, viewport, elements});
    })()
"""
