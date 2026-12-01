import xml.etree.ElementTree as ET

tree = ET.parse(r'C:/Users/w/.gemini/antigravity/brain/adeed3bc-14ae-4d26-837c-897f24ffe968/ui_dump_expanded.xml')
for node in tree.iter():
    text = node.attrib.get('text', '')
    desc = node.attrib.get('content-desc', '')
    res_id = node.attrib.get('resource-id', '')
    pkg = node.attrib.get('package', '')
    bounds = node.attrib.get('bounds', '')
    if any(k in text or k in desc for k in ['perplexity.ai', 'Address', 'Search or enter']):
        print(f"text={text!r} desc={desc!r} bounds={bounds}")
