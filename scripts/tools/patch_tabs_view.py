with open('app/src/main/res/layout/activity_main.xml', 'r', encoding='utf-8') as f:
    c = f.read()

target = '''        <include
            android:id="@+id/toolbar_include"
            layout="@layout/toolbar"
            android:layout_width="match_parent"
            android:layout_height="wrap_content"
            android:layout_gravity="bottom" />'''

replacement = target + '''

        <androidx.compose.ui.platform.ComposeView
            android:id="@+id/tabs_compose_view"
            android:layout_width="match_parent"
            android:layout_height="match_parent"
            android:visibility="gone" />'''

if target in c:
    with open('app/src/main/res/layout/activity_main.xml', 'w', encoding='utf-8') as f:
        f.write(c.replace(target, replacement, 1))
    print("tabs_compose_view added successfully to activity_main.xml")
else:
    print("target not found in activity_main.xml")
