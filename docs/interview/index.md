---
layout: default
title: 모의 면접 보관함
permalink: /interview/
---
<section class="hero">
  <h1>모의 면접 보관함</h1>
  <p>내 코드(defect-lab, ai-publisher)를 근거로 매일 5문항씩 꼬리 질문을 받고, 답하면 채점 결과를 함께 남겨요.</p>
</section>
{% assign items = site.pages | where: "layout", "interview" | sort: "date" | reverse %}
<ul class="log-list interview-list">
{% for p in items %}
  <li><a href="{{ p.url | relative_url }}"><time>{{ p.date | date: '%Y.%m.%d' }}</time><span>{{ p.topics | join: ' · ' }}</span><em class="status {% if p.score %}done{% endif %}">{% if p.score %}{{ p.score }}점{% else %}{{ p.status }}{% endif %}</em></a></li>
{% endfor %}
</ul>
